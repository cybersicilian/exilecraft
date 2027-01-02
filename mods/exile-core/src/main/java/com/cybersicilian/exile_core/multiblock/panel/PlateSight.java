package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.multiblock.form.FrameSocket;
import java.util.List;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels.Act;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels.Show;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * One short-lived detail stream for a player pointing directly at a synchronized plate. Browsing
 * does not open a menu, adopt a machine, reveal a crew roster, or leave a server polling a factory.
 * A new aim, dimension, host or open menu invalidates the old controls. Both streams use the exact
 * same panel codec, trace, validated host operations and changed-field encoder.
 */
public final class PlateSight {
    public static final String LOOK = "look";
    public static final String INSPECT = "read_fitting";
    public static final int PERIOD = 5;
    private static final int LEASE = 20;
    private static final Map<UUID, Cursor> viewers = new HashMap<>();
    public static volatile BiConsumer<Integer, MachinePanel> onSight = (id, panel) -> {};
    private static PanelBands baseline;
    private static int receiving;

    private PlateSight() {}

    public record Request(int session, Act act) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "plate_gesture"));
        static final StreamCodec<RegistryFriendlyByteBuf,Request> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Request::session, Act.CODEC, Request::act, Request::new);
        @Override public Type<Request> type() { return TYPE; }
    }

    record Frame(int session, Show view) implements CustomPacketPayload {
        static final Type<Frame> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "plate_sight"));
        static final StreamCodec<RegistryFriendlyByteBuf,Frame> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Frame::session, Show.CODEC, Frame::view, Frame::new);
        @Override public Type<Frame> type() { return TYPE; }
    }

    static void register(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent e) -> {
            var channel = e.registrar("1");
            channel.playToServer(Request.TYPE, Request.CODEC, (request, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer player) handle(player, request);
            }));
            e.registrar(MachinePanels.VIEW_VERSION).playToClient(Frame.TYPE, Frame.CODEC, (frame, ctx) -> ctx.enqueueWork(() ->
                    accept(frame,ctx.player().registryAccess())));
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> forget(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> viewers.clear());
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            int tick = e.getServer().getTickCount();
            if (!viewers.isEmpty() && tick % LEASE == 0) viewers.values().removeIf(v -> tick - v.last > LEASE);
        });
    }

    public static void clear() { baseline = null; receiving = 0; }

    static void forget(UUID id) { viewers.remove(id); }

    // Gauge values and lever position can change while the player holds a control.
    // Only the identity of the physical mount and its installation invalidate the grip.
    record Target(BlockPos offset, Direction face, MachinePlates.Mount mount, Object part, long revision) {
        private record Installation(Object rack,List<BlockPos> cells,boolean console) {}

        static Target of(MachinePlates.Plate plate, Object part) {
            return of(plate,part,List.of(plate.control()));
        }

        static Target of(MachinePlates.Plate plate, Object part, List<BlockPos> cells) {
            return of(plate,part,cells,cells.size()>1);
        }

        static Target of(MachinePlates.Plate plate, Object part, List<BlockPos> cells,boolean console) {
            // Reload replaces the rack on the same part and restarts face counters.
            // Keep the rack identity and the chosen face revision independent of adjacent refits.
            if (part instanceof FormedPartBlockEntity f && f.fitted()) {
                var rack = f.rack();
                return new Target(plate.control(), plate.face(), plate.mount(), new Installation(rack,List.copyOf(cells),console), rack.revision(plate.face()));
            }
            return new Target(plate.control(), plate.face(), plate.mount(), part, 0);
        }
    }

    static final class Cursor {
        int last;
        int asked, touched;
        boolean sampled, operated;
        int session;
        MachinePanels.Watch watch;
        final PanelKnowledge.Delivery inspection=new PanelKnowledge.Delivery();
        Object owner;
        Target target;

        boolean due(int tick, boolean look) {
            if (look && sampled && tick - asked < PERIOD - 1) return false;
            if (!look && operated && tick == touched) return false;
            if (look) { sampled = true; asked = tick; }
            else { operated = true; touched = tick; }
            return true;
        }

        boolean matches(GlobalPos at, Object owner, int id, int now, Target next) {
            return matches(at, owner, id, now) && next != null && next.equals(target);
        }

        /** A heartbeat may keep one grip alive. It cannot transfer it to another fitting. */
        boolean invalidated(GlobalPos at, Object owner, int id, int now, Target next) {
            return session == id && !matches(at, owner, id, now, next);
        }

        /** The physical lever is covered while this user sees the detailed desk on this
         * face. A native use can still open the inventory. It must not throw a hidden lever. */
        boolean covers(GlobalPos at, MachinePlates.Plate plate, int now) {
            return watch != null && at.equals(watch.at) && now - last <= LEASE && target != null
                    && target.offset().equals(plate.control()) && target.face() == plate.face();
        }

        void release(ServerPlayer player) {
            if (watch == null) return;
            ToClient.send(player, new Frame(session, new Show(new PanelBands(new byte[PanelBands.COUNT][]), false)));
            watch = null;
            owner = null;
            target = null;
        }

        boolean matches(GlobalPos at, Object owner, int id, int now) {
            return watch != null && now - last <= LEASE && session == id && this.owner == owner && at.equals(watch.at);
        }
    }

    static boolean covers(ServerPlayer player, BlockPos origin, MachinePlates.Plate plate) {
        var cursor = viewers.get(player.getUUID());
        var level = player.serverLevel();
        return cursor != null && cursor.covers(GlobalPos.of(level.dimension(), origin), plate,
                level.getServer().getTickCount());
    }

    static boolean operation(String action) {
        return switch (action) {
            case MachinePanels.SETTING, MachinePanels.ADJUST, MachinePanels.LOCK, MachinePanels.CRANK -> true;
            default -> false;
        };
    }

    /** Resolve the server's ray first. No client-supplied extension position or gauge index. */
    static Target aimed(ServerPlayer p, BlockPos origin, MachinePlates.Plate base) {
        var level = p.serverLevel();
        var hit = p.pick(p.blockInteractionRange() + .25, 1, false);
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) return null;
        var cell = block.getBlockPos();
        if (!level.isLoaded(cell) || !p.canInteractWithBlock(cell, .25)
                || !level.mayInteract(p, cell) || !level.mayInteract(p, origin)) return null;
        var plate = base;
        var offset = cell.subtract(origin);
        var footprint = List.of(offset);
        boolean console=false, fitted=false;
        if (level.getBlockEntity(origin) instanceof FormedMasterBlockEntity master && !master.frameOffsets().isEmpty()) {
            if (!master.frameOffsets().contains(offset)) return null;
            var tile = PanelWall.active(PanelWall.tiles(master), offset, block.getDirection());
            if (tile == null) return null;
            plate = tile.mount(base);
            footprint = tile.shape().cells();
            console=tile.shape().console();
            fitted=true;
        } else if (!base.control().equals(offset)) return null;
        if (plate == null || block.getDirection() != plate.face()) return null;
        var eye = p.getEyePosition().subtract(Vec3.atCenterOf(cell));
        if (fitted) eye=PanelWall.localEye(eye,plate.face());
        boolean single=fitted && !console;
        return plate.aimedAtCabinet(PanelWall.plateSpace(eye,single),PanelWall.plateSpace(p.getViewVector(1f),single))
                ? Target.of(plate, level.getBlockEntity(cell), footprint,console) : null;
    }

    private static boolean passive(ServerPlayer p,BlockPos pos) {
        if(!p.canInteractWithBlock(pos,0) || !p.serverLevel().mayInteract(p,pos))return false;
        var hit=p.pick(p.blockInteractionRange(),1,false);
        if(!(hit instanceof BlockHitResult block) || hit.getType()!=HitResult.Type.BLOCK
                || !block.getBlockPos().equals(pos) || block.getDirection().getStepY()!=0) return false;
        var side=block.getDirection();
        var tile=p.serverLevel().getBlockEntity(pos);
        if(tile instanceof InfoPanelEntity receiver)
            return receiver.getBlockState().getBlock() instanceof InfoPanelBlock
                    && receiver.getBlockState().getValue(InfoPanelBlock.FACING)==side;
        return tile instanceof FormedPartBlockEntity part && part.fitted()
                && part.rack().role(side)==FrameSocket.Role.PANEL;
    }

    private static void handle(ServerPlayer p, Request request) {
        int id = request.session();
        var msg = request.act();
        var pos = msg.at();
        boolean look = LOOK.equals(msg.action());
        if (id == 0 || !look && !operation(msg.action()) || !p.isAlive() || p.isSpectator()
                || p.isShiftKeyDown() || MachinePanels.openFor(p.getUUID()) || !ToClient.canReceive(p, Frame.TYPE)) return;
        var level = p.serverLevel();
        int now = level.getServer().getTickCount();
        var cursor = viewers.computeIfAbsent(p.getUUID(), ignored -> new Cursor());
        if (!cursor.due(now, look)) return;
        if (!level.isLoaded(pos) || !MachinePanels.inReach(p, pos)) {
            if (cursor.session == id) cursor.release(p);
            return;
        }
        if (look && INSPECT.equals(msg.arg())) {
            // Reading a remote plate does not subscribe to the machine behind
            // its cable, extend an old grip, or authorize any command.
            if (passive(p,pos)) {
                cursor.release(p);
                cursor.last=now;
                cursor.inspection.send(p);
            }
            return;
        }
        var plate = MachinePlates.at(level, pos);
        var target = plate.isEmpty() ? null : aimed(p, pos, plate.get());
        var at = GlobalPos.of(level.dimension(), pos);
        var be = level.getBlockEntity(pos);
        Object owner = be != null ? be : level.getChunkAt(pos);
        if (cursor.invalidated(at, owner, id, now, target)) {
            cursor.release(p);
            return;
        }
        if (target == null) return;
        boolean fresh = cursor.session != id;
        if (fresh && !look) return;
        var host = MachinePanels.host(level, pos).filter(h -> h.controllerPos().equals(pos)).orElse(null);
        if (host == null) return;
        if (fresh) {
            cursor.watch = new MachinePanels.Watch(at);
            cursor.owner = owner;
            cursor.target = target;
            cursor.session = id;
        }
        cursor.last = now;
        if (!look && !MachinePanels.operate(p, host, msg)) return;
        cursor.watch.send(p, MachinePanels.common(host, true), cursor.watch.sent == null, id);
    }

    static void accept(Frame frame, RegistryAccess access) {
        var message = frame.view();
        if (message.bands().mask() == 0) {
            if (receiving == frame.session()) clear();
            onSight.accept(frame.session(), null);
            return;
        }
        if (message.opens()) {
            baseline = null;
            receiving = frame.session();
        } else if (receiving != frame.session() || baseline == null) return;
        baseline = message.bands().applyTo(baseline);
        onSight.accept(receiving, MachinePanelCodec.decode(access, baseline, false));
    }
}
