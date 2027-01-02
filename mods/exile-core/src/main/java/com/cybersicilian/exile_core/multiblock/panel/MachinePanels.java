package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.multiblock.form.PanelGrip;
import com.cybersicilian.exile_core.multiblock.form.ControlPart;
import com.cybersicilian.exile_core.multiblock.form.SiteFrames;
import com.cybersicilian.exile_core.multiblock.form.NativeCabinet;
import net.minecraft.core.RegistryAccess;
import com.cybersicilian.exile_core.multiblock.upgrade.UpgradeTable;
import net.minecraft.network.chat.HoverEvent;
import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeEffect;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.CrewAccess;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.Fittings;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades;
import com.cybersicilian.exile_core.multiblock.form.RackBanks;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.work.Workables;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Machine panels (#2552, docs/multiblock-look-and-panels.md § The machine panel): an empty-handed use on a formed
 * machine's control part ({@link com.cybersicilian.exile_core.multiblock.form.ControlPart}), or on a station's or room
 * hub's plate (#2556), opens one Dusk panel kit, filled from its {@link MachineHost}, and keeps it current while the
 * player stays in reach. Clicks come back as {@link Act}s: settings, the why-mark's ghost, the upgrade ghosts and the
 * crew are the kit's own; anything else goes to the host ({@link MachineHost#act}).
 */
public final class MachinePanels {
    /** How far from the controller or its plate a player may stand and keep the panel. */
    public static final double REACH = 8;
    static final int REFRESH_TICKS = 10;
    /** Every channel carrying a Show must negotiate the same recipe-band encoding. */
    static final String VIEW_VERSION = "5";
    static final int MAX_GHOSTS = 8;
    public static final String CLOSE = "close", SETTING = "setting", WHY = "why", GHOST = "ghost";
    /** A click on a row of the Jobs band (#2669): ghosts the station the job stands at, with what it makes. */
    public static final String JOB = "job";
    /**
     * The Flow and Recipe bands' acts, which go to the machine's {@link MachinePanelSource#act} (#2582). Flow: {@code arg}
     * is {@link #IN} or {@link #OUT}, {@code value} the buffer's index; {@link #TAKE} takes its stack to the player,
     * {@link #PUT} puts the player's main-hand stack in, {@link #LOCK} locks or frees the slot. Recipe: {@code value} is
     * the queue index. {@link #PICK} selects the recipe when the host exposes that action. Only declared gestures
     * are accepted. A sample order uses {@link #ORDER} at a public counter with a rack.
     */
    public static final String TAKE = "take", PUT = "put", ORDER = "order", LOCK = "lock", PICK = "pick", CRANK = "crank", ADJUST = "adjust";
    /** Retained for source compatibility. No native host offers these actions. */
    @Deprecated public static final String RECIPE_LOCK = "recipe_lock", RAISE = "raise";
    public static final String IN = "in", OUT = "out";
    /**
     * The Crew band's acts, the kit's own (#2583): {@code arg} is the hand's UUID. {@link #CREW_ON} puts a free hand to
     * work at the machine's {@link #workCell}, {@link #CREW_OFF} takes one off it, through {@link CrewAccess}.
     */
    public static final String CREW_ON = "crew_on", CREW_OFF = "crew_off";

    /** Server to client: the panel, opening it or refreshing the one open. */
    record Show(PanelBands bands, boolean opens) implements CustomPacketPayload {
        public static final Type<Show> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "machine_panel"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Show> CODEC = StreamCodec.of(
                (b, msg) -> {
                    b.writeBoolean(msg.opens);
                    b.writeVarInt(msg.bands.mask());
                    for (var field : msg.bands.fields()) if (field != null) b.writeByteArray(field);
                }, b -> {
                    boolean opens = b.readBoolean();
                    int mask = b.readVarInt();
                    if ((mask & ~PanelBands.ALL) != 0 || (opens && mask != PanelBands.ALL))
                        throw new IllegalArgumentException("invalid panel fields");
                    var fields = new byte[PanelBands.COUNT][];
                    for (int i = 0; i < fields.length; i++) if ((mask & (1 << i)) != 0) {
                        fields[i] = b.readByteArray(Math.min(b.readableBytes(), 1 << 20));
                    }
                    return new Show(new PanelBands(fields), opens);
                });

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: a click in the panel of the machine at {@code at}. */
    public record Act(BlockPos at, String action, String arg, int value) implements CustomPacketPayload {
        public static final Type<Act> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "machine_panel_act"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Act::at, ByteBufCodecs.stringUtf8(64), Act::action, ByteBufCodecs.stringUtf8(256), Act::arg,
                ByteBufCodecs.VAR_INT, Act::value, Act::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Set by the client init so this class never loads client code on a server. */
    public static volatile Consumer<MachinePanel> onShow = p -> {};
    public static volatile Runnable onRemoved = () -> {};

    // Client thread. Every open replaces the entire baseline before any ordered refreshes.
    private static PanelBands received;

    static final class Watch {
        final GlobalPos at;
        NativeCabinet cabinet;
        PanelGrip grip;
        BlockPos rackHost() { return cabinet==null?at.pos():cabinet.root(); }
        boolean rackControl(MachineHost host) { return cabinet!=null || !(host instanceof MachineHost.Monitor); }
        PanelBands sent;
        final SignalTrace trace = new SignalTrace();
        final com.cybersicilian.exile_core.multiblock.form.RackDesk directory =
                new com.cybersicilian.exile_core.multiblock.form.RackDesk();

        void screen(ServerPlayer viewer, MachineHost host, Common common, boolean opens) {
            send(viewer, common, opens);
            // A new lease carries its own ticket. A sight heartbeat never opens this directory.
            if (sent!=null) directory.send(viewer, at.pos(), rackHost(), rackControl(host), opens);
        }
        final PanelKnowledge.Delivery skills = new PanelKnowledge.Delivery();

        Watch(GlobalPos at) { this.at = at; }

        void send(ServerPlayer viewer, Common common, boolean opens) {
            send(viewer, common, opens, 0);
        }

        void send(ServerPlayer viewer, Common common, boolean opens, int sight) {
            skills.send(viewer);
            var frame = trace.observe(common.sample());
            boolean detailed = ToClient.canReceive(viewer, ResourceFrame.TYPE);
            if (!detailed) frame = frame.withoutContents();
            PanelBands current = common.forViewer(viewer).withSignals(MachinePanelCodec.signals(viewer.registryAccess(),frame));
            PanelBands changes = current.since(sent);
            if (changes.mask() == 0) return;
            var message = new Show(changes, opens);
            CustomPacketPayload packet = detailed ? new ResourceFrame(sight, message)
                    : sight == 0 ? message : new PlateSight.Frame(sight, message);
            if (ToClient.send(viewer, packet)) sent = current;
        }
    }

    /** Who has which machine's panel open. */
    private static final Map<UUID, Watch> WATCHING = new ConcurrentHashMap<>();
    /** Finders for hosts whose block entities can't implement {@link MachineHost.Hosted} (#2588). */
    private static final List<MachineHost.Resolver> RESOLVERS = new CopyOnWriteArrayList<>();

    private MachinePanels() {}

    public static void init(IEventBus modBus) {
        BlockEntityHost.register(modBus);
        PlateSight.register(modBus);
        com.cybersicilian.exile_core.multiblock.works.Works.init(modBus);   // the Ledger's Works page (#2553)
        modBus.addListener((RegisterPayloadHandlersEvent e) -> {
            var r = e.registrar("1");
            PanelKnowledge.register(r);
            UpgradePage.register(e.registrar(VIEW_VERSION));
            ResourceFrame.register(e.registrar(VIEW_VERSION));
            e.registrar(VIEW_VERSION).playToClient(Show.TYPE, Show.CODEC, (msg, ctx) -> ctx.enqueueWork(() ->
                    accept(msg,ctx.player().registryAccess())));
            r.playToServer(Act.TYPE, Act.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer player) act(player, msg);
            }));
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (!WATCHING.isEmpty() && e.getServer().getTickCount() % REFRESH_TICKS == 0) refresh(e.getServer());
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> WATCHING.remove(e.getEntity().getUUID()));
    }

    /** Adds a finder for hosts another mod's block entities can't name themselves (IE's kept machines, #2588). */
    public static void addHost(MachineHost.Resolver resolver) { RESOLVERS.add(resolver); }

    /**
     * The panel host at a cell, if one stands there now: a formed machine's master, a block entity that is
     * {@link MachineHost.Hosted}, else the first {@link #addHost} finder that answers.
     */
    public static Optional<MachineHost> host(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return Optional.empty();
        var be = level.getBlockEntity(pos);
        if (be instanceof FormedMasterBlockEntity m)
            return m.unforming() || m.knownLayout().isEmpty() || m.definition().equals(FormedMasterBlockEntity.UNFORMED)
                    ? Optional.empty() : Optional.of(new FormedHost(m));
        if (be instanceof MachineHost.Hosted h) return h.machineHost();
        for (MachineHost.Resolver r : RESOLVERS) {
            Optional<MachineHost> found = r.at(level, pos);
            if (found.isPresent()) return found;
        }
        return Optional.empty();
    }

    /** The panel source of a formed machine: its behaviour, when that implements one. */
    public static Optional<MachinePanelSource> source(FormedMachine machine) {
        return FormBehaviours.of(machine.definition()).filter(MachinePanelSource.class::isInstance).map(MachinePanelSource.class::cast);
    }

    /**
     * A use on a formed cell, before the behaviour sees it: an empty main hand on the control part's plate opens the
     * panel (on the server) and takes the use. Both sides read the plate from the machine's synced data.
     */
    public static boolean opens(FormedMasterBlockEntity master, BlockPos pos, Player player, InteractionHand hand, ItemStack stack) {
        return usePlate(master, pos, player, hand, stack, null);
    }

    /** Empty hand on the physical run lever operates it directly. Other hand uses are unchanged. */
    public static boolean usePlate(FormedMasterBlockEntity master, BlockPos pos, Player player, InteractionHand hand,
                                   ItemStack stack, @javax.annotation.Nullable BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !stack.isEmpty() || player.isShiftKeyDown()) return false;
        // Modular builds expose their paid cabinets only through PanelWall.
        if (!master.frameOffsets().isEmpty()) return false;
        var plate = MachinePlates.of(master.data());
        if (plate.isEmpty()) return false;
        var relative = pos.subtract(master.controllerPos());
        if (!relative.equals(plate.get().control())) {
            // A remote client does not have the form table. The server resolves the
            // original empty-hand access independently. It cannot throw a remote lever.
            if (!(player instanceof ServerPlayer sp) || !sp.isAlive() || sp.isSpectator()
                    || !sp.canInteractWithBlock(pos, .25) || !sp.level().mayInteract(sp, pos)
                    || !sp.level().mayInteract(sp, master.controllerPos())) return false;
            var control = ControlPart.of(master).orElse(null);
            if (control == null || control.part().equals(control.station())
                    || master.knownLayout().filter(layout -> control.accessOnly(layout, relative, plate.get().control())).isEmpty())
                return false;
            open(sp, master);
            return true;
        }
        if (player instanceof ServerPlayer sp) {
            if (hit == null) open(sp, master);
            else atPlate(sp, new FormedHost(master), plate.get(), hit);
        }
        return true;
    }

    static void atPlate(ServerPlayer player, MachineHost host, MachinePlates.Plate plate, BlockHitResult hit) {
        BlockPos cell = host.controllerPos().offset(plate.control());
        if (!player.isShiftKeyDown() && cell.equals(hit.getBlockPos())
                && plate.hitsLever(hit.getDirection(), hit.getLocation().subtract(Vec3.atCenterOf(cell)))
                && host.settings().contains(MachineSettings.RUN)) {
            if (player.isSpectator() || !player.isAlive() || !player.getMainHandItem().isEmpty()
                    || host instanceof MachineHost.Monitor || !player.canInteractWithBlock(cell, 1.0)
                    || !player.level().mayInteract(player, cell)
                    || !player.serverLevel().mayInteract(player, host.controllerPos())) return;
            // Native use must not toggle an invisible old lever under a feed gate or
            // a reading. This also covers the round trip before the first desk snapshot
            // and a delayed release after refitting. Only a legacy connection uses
            // the single-lever geometry. New gestures still require an active sight lease.
            if (player.connection != null && player.connection.hasChannel(PlateSight.Request.TYPE)
                    || PlateSight.covers(player, host.controllerPos(), plate)) {
                open(player, host);
                return;
            }
            int next = 1 - MachineSettings.get(host, MachineSettings.RUN);
            MachineSettings.set(host, MachineSettings.RUN, next);
            host.refreshPlate();
            player.level().playSound(null, cell, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3f, next == 0 ? 0.6f : 0.5f);
        } else open(player, host);
    }

    /** Opens a formed machine's panel for {@code player} and keeps it current. */
    public static void open(ServerPlayer player, FormedMasterBlockEntity master) { open(player, new FormedHost(master)); }

    /** Opens the panel of the host at {@code pos}, if one stands there; true when it opened. */
    public static boolean open(ServerPlayer player, BlockPos pos) {
        Optional<MachineHost> found = host(player.serverLevel(), pos);
        found.ifPresent(h -> open(player, h));
        return found.isPresent();
    }

    /** Opens a host's panel for {@code player} and keeps it current. */
    public static void open(ServerPlayer player, MachineHost host) {
        // Works may open a nearby modular cabinet from its directory. It must still
        // select a real paid face, with the same lease as a physical click.
        if (host instanceof FormedHost formed && formed.machine() instanceof FormedMasterBlockEntity master
                && !master.frameOffsets().isEmpty()) {
            for (var tile:PanelWall.tiles(master)) {
                var cell=master.controllerPos().offset(tile.offset());
                if (openFitted(player,master.controllerPos(),cell,tile.face())) return;
            }
            return;
        }
        start(player,host,null);
    }

    public static boolean openFitted(ServerPlayer player,BlockPos root,BlockPos cell,net.minecraft.core.Direction side) {
        var grip=PanelGrip.at(player,root,cell,side);
        if (grip==null) return false;
        var machine=host(player.serverLevel(),root);
        if (machine.isEmpty() || !root.equals(machine.get().controllerPos())) return false;
        start(player,machine.get(),grip);
        return true;
    }

    private static void start(ServerPlayer player,MachineHost host,PanelGrip grip) {
        if (host instanceof FormedHost formed && formed.machine() instanceof FormedMasterBlockEntity master
                && player.serverLevel().mayInteract(player, master.getBlockPos()))
            com.cybersicilian.exile_core.progress.OperatorCredit.attend(master, player);
        Watch watch = new Watch(GlobalPos.of(player.level().dimension(), host.controllerPos().immutable()));
        watch.grip=grip;
        PlateSight.forget(player.getUUID());
        if (host instanceof NativeCabinet cabinet) {
            if (!cabinet.valid(player)) return;
            watch.cabinet=cabinet;
            WATCHING.put(player.getUUID(),watch);
            watch.screen(player,host,common(host),true);
            return;
        }
        WATCHING.put(player.getUUID(), watch);
        com.cybersicilian.exile_core.multiblock.works.Works.adopt(player, host);   // a machine from before Works joins its first user's
        host.refreshPlate();
        watch.screen(player, host, common(host), true);
    }

    private static void refresh(MinecraftServer server) {
        Map<GlobalPos, Common> panels = new java.util.HashMap<>();
        for (Iterator<Map.Entry<UUID, Watch>> it = WATCHING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Watch> e = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            Optional<MachineHost> master = player == null ? Optional.empty() : watched(player, e.getValue());
            if (master.isEmpty()) {
                if (player != null && e.getValue().sent != null)
                    ToClient.send(player, new Show(new PanelBands(new byte[PanelBands.COUNT][]), false));
                it.remove();
                continue;
            }
            Watch watch = e.getValue();
            // Two faces at one cell may expose different sided readings.
            var frame=watch.cabinet==null?panels.computeIfAbsent(watch.at, ignored -> common(master.get()))
                    :common(master.get());
            watch.screen(player, master.get(), frame, false);
        }
    }

    /** The host at {@code at}, if it still stands (formed, placed) in the player's level and within reach. */
    private static Optional<MachineHost> watched(ServerPlayer player, Watch watch) {
        var at=watch.at;
        ServerLevel level = player.serverLevel();
        if (!player.isAlive() || !level.dimension().equals(at.dimension())) return Optional.empty();
        if (watch.cabinet!=null) return watch.cabinet.valid(player)?Optional.of(watch.cabinet):Optional.empty();
        if (watch.grip!=null) {
            if (!watch.grip.valid(player,at.pos())) return Optional.empty();
        } else if (!inReach(player,at.pos())) return Optional.empty();
        var found=host(level,at.pos());
        if (watch.grip==null && found.orElse(null) instanceof FormedHost fitted
                && fitted.machine() instanceof FormedMasterBlockEntity master && !master.frameOffsets().isEmpty())
            return Optional.empty();
        return found;
    }

    /** Keep an edge-mounted plate usable on large frames. The client and server use the same synced offset. */
    public static boolean inReach(Player player, BlockPos pos) {
        if (player.distanceToSqr(Vec3.atCenterOf(pos)) <= REACH * REACH) return true;
        var level = player.level();
        if (!level.isLoaded(pos)) return false;
        if (!(level.getBlockEntity(pos) instanceof FormedMasterBlockEntity master)) return SiteFrames.inReach(player,pos);
        var base = MachinePlates.of(master.data());
        if (base.isEmpty()) return false;
        if (player.distanceToSqr(Vec3.atCenterOf(pos.offset(base.get().control()))) <= REACH * REACH) return true;
        for (var tile : PanelWall.tiles(master)) {
            BlockPos cell = pos.offset(tile.offset());
            if (player.distanceToSqr(Vec3.atCenterOf(cell)) <= REACH * REACH && level.mayInteract(player, cell)) return true;
        }
        return false;
    }

    private static void act(ServerPlayer player, Act msg) {
        Watch watch = WATCHING.get(player.getUUID());
        if (watch == null || !watch.at.pos().equals(msg.at())) return;
        GlobalPos at = watch.at;
        if (msg.action().equals(CLOSE)) {
            WATCHING.remove(player.getUUID());
            return;
        }
        if (UpgradePage.action(msg.action()) && !watch.directory.begin(player.getServer().getTickCount())) return;
        Optional<MachineHost> found = watched(player, watch);
        if (found.isEmpty() || player.isSpectator() || !player.isAlive()) return;
        MachineHost host = found.get();
        if (UpgradePage.action(msg.action())) {
            boolean writable=watch.rackControl(host);
            watch.directory.request(player,msg,watch.rackHost(),writable);
            watch.directory.send(player,at.pos(),watch.rackHost(),writable,false);
            return;
        }
        if (watch.cabinet!=null) return;
        if (operate(player, host, msg)) watch.screen(player, host, common(host), false);
    }

    static boolean openFor(UUID id) { return WATCHING.containsKey(id); }

    /** Both approaches use the very same command checks. Only the owner of the stream sends a reply. */
    static boolean operate(ServerPlayer player, MachineHost host, Act msg) {
        if (host instanceof MachineHost.Monitor && !WHY.equals(msg.action()) && !JOB.equals(msg.action())) return false;
        // A viewer may outlive a claim change. Recheck the controller for every mutation.
        if (!WHY.equals(msg.action()) && !GHOST.equals(msg.action()) && !JOB.equals(msg.action())
                && !player.serverLevel().mayInteract(player, host.controllerPos())) return false;
        switch (msg.action()) {
            case QueueView.ACTION -> {
                if (!(host instanceof FormedHost formed) || !player.mayBuild()
                        || !com.cybersicilian.exile_core.multiblock.form.OrderBook.edit(
                                formed.machine(), player, msg.arg(), msg.value())) return false;
            }
            case ADJUST -> {
                if (host instanceof FormedHost formed && formed.machine() instanceof FormedMasterBlockEntity master)
                    master.governor().set(host.ports(),msg.arg(),msg.value());
                else return false;
            }
            case SETTING -> {
                var option=host.settings().stream().filter(d -> d.id().equals(msg.arg())
                        && msg.value() >= 0 && msg.value() < d.options()).findFirst();
                if (option.isEmpty()) return false;
                MachineSettings.set(host,option.get(),msg.value());
            }
            case WHY -> {
                MachinePanel.State s = host.state();
                if (s.at() != null) Cue.want(player, s.at(), s.wanted().isEmpty() ? new ItemStack[0] : new ItemStack[] {s.wanted()});
            }
            case JOB -> {
                List<MachinePanel.Job> jobs = host.jobs();
                int i = msg.value();
                if (i >= 0 && i < jobs.size() && jobs.get(i).at() != null)
                    Cue.want(player, jobs.get(i).at(), jobs.get(i).product().isEmpty() ? new ItemStack[0] : new ItemStack[] {jobs.get(i).product()});
            }
            case GHOST -> {
                if (host instanceof FormedHost formed)
                    Fittings.preview(formed.machine(), player);
                List<UpgradeSearch.Pos> open = upgrades(host).open();
                int shown = 0;
                for (UpgradeSearch.Pos p : open) {
                    var pos = new BlockPos(p.x(), p.y(), p.z());
                    if (!host.level().isLoaded(pos) || !host.level().getBlockState(pos).canBeReplaced()) continue;
                    Cue.want(player, pos, new ItemStack[0]);
                    if (++shown >= MAX_GHOSTS) break;
                }
            }
            case CREW_ON, CREW_OFF -> host.workCell().ifPresent(cell -> hand(msg.arg()).ifPresent(who -> {
                if (msg.action().equals(CREW_ON)) CrewAccess.get().assign(player, cell, who);
                else CrewAccess.get().release(player, cell, who);
            }));
            case PICK -> {
                var recipe = host.recipe();
                if (recipe.selectable() && msg.value() >= 0 && msg.value() < recipe.queue().size())
                    host.act(player, msg.action(), msg.arg(), msg.value());
            }
            case TAKE, PUT, LOCK, ORDER, CRANK -> {
                if (!permitted(host.flow(), msg)) return false;
                host.act(player, msg.action(), msg.arg(), msg.value());
            }
            default -> { return false; }
        }
        host.refreshPlate();
        return true;
    }

    /** One refresh only. No viewer or list of available crew enters the shared host snapshot. */
    record Common(PanelBands bands, Optional<BlockPos> cell, SignalTrace.Sample sample) {
        PanelBands forViewer(ServerPlayer viewer) {
            if (cell.isEmpty()) return bands;
            var hands = CrewAccess.get().hands(viewer, cell.get());
            return hands.isEmpty() ? bands : bands.withCrew(MachinePanelCodec.crew(viewer.registryAccess(), hands));
        }
    }

    private static Common common(MachineHost h) { return common(h, false); }

    static Common common(MachineHost h, boolean inWorld) {
        // The face needs no fitting search, crew list or viewer inventory. Work data still comes from the live host.
        Optional<BlockPos> cell = inWorld ? Optional.empty() : h.workCell();
        var panel = samplePanel(h,cell,inWorld);
        return new Common(MachinePanelCodec.encode(h.level().registryAccess(), panel), cell, MachineSensors.observe(h,panel));
    }

    /** The plate's own readings without a viewer, packet, graph history or crew query. */
    public static PanelSignals instruments(MachineHost h) {
        return MachineSensors.observe(h,samplePanel(h,Optional.empty(),true)).values();
    }

    private static MachinePanel samplePanel(MachineHost h,Optional<BlockPos> cell,boolean inWorld) {
        return new MachinePanel(h.controllerPos(), h.name(), h.era(), h.state(), h.gauges(), h.flow(), h.recipe(),
                MachineSettings.shown(h, h.settings()), inWorld ? MachinePanel.Upgrades.NONE : upgradeBand(h), List.of(),
                cell.isPresent() && CrewAccess.any(), MachineRecord.series(h), h.jobs(), h.ports(), false);
    }

    /** The cell a machine's crew works (#2583): its source's {@link MachinePanelSource#workCell}, else its kept station. */
    public static Optional<BlockPos> workCell(FormedMachine machine) {
        Optional<MachinePanelSource> source = source(machine);
        return source.isPresent() ? source.get().workCell(machine) : keptStation(machine);
    }

    /** The first kept cell with a {@link com.cybersicilian.exile_core.work.Workable} station on it (a kiln's hatch). */
    public static Optional<BlockPos> keptStation(FormedMachine machine) {
        for (FormLayout.PartCell c : machine.layout().kept()) {
            BlockPos p = machine.worldPos(c);
            if (Workables.is(machine.level(), p)) return Optional.of(p);
        }
        return Optional.empty();
    }

    private static Optional<UUID> hand(String arg) {
        try {
            return Optional.of(UUID.fromString(arg));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    /** Hands a stack taken from a machine to the player: into the inventory, or at their feet when it is full. */
    public static void give(ServerPlayer player, ItemStack stack) {
        if (!stack.isEmpty() && !player.getInventory().add(stack)) player.drop(stack, false);
    }

    /** A machine's name: {@code <ns>.multiblock.<path>}. */
    public static Component name(FormedMachine machine) {
        return Component.translatable(machine.definition().getNamespace() + ".multiblock." + machine.definition().getPath());
    }

    /** Every cell the machine covers, replaced or kept, in world positions: where its upgrades stand against it. */
    public static List<BlockPos> footprint(FormedMachine machine) {
        FormLayout layout = machine.layout();
        List<BlockPos> out = new ArrayList<>(layout.cells().size() + layout.kept().size());
        for (FormLayout.PartCell c : layout.cells()) out.add(machine.worldPos(c));
        for (FormLayout.PartCell c : layout.kept()) out.add(machine.worldPos(c));
        return out;
    }

    /** The upgrades on a formed machine, by its definition's {@code "upgrades"} block (slots and act). */
    public static UpgradeSearch.Result upgrades(FormedMachine machine) { return upgrades(new FormedHost(machine)); }

    /** The upgrades standing against a host's footprint, by its {@link MachineHost#upgradeSpec}. */
    public static UpgradeSearch.Result upgrades(MachineHost host) {
        var legacy=legacy(host);
        return host.level() instanceof ServerLevel level ? RackBanks.apply(level,host.controllerPos(),legacy) : legacy;
    }

    public static UpgradeSearch.Result legacy(FormedMachine machine) { return legacy(new FormedHost(machine)); }

    private static UpgradeSearch.Result legacy(MachineHost host) {
        MultiblockDefinition.UpgradeSpec spec = host.upgradeSpec();
        if (spec.slots() == 0 || !(host.level() instanceof ServerLevel level)) return UpgradeSearch.Result.NONE;
        if (host instanceof FormedHost formed) {
            var profile = Fittings.of(formed.machine());
            var external = MachineUpgrades.read(level, host.footprint(), spec.slots(), spec.act(), profile::accepts, profile::acceptsLoose);
            return com.cybersicilian.exile_core.multiblock.form.FrameComponent.apply(formed.machine(), external);
        }
        var kinds = host.upgradeKinds();
        return kinds.isEmpty() ? MachineUpgrades.read(level, host.footprint(), spec.slots(), spec.act())
                : MachineUpgrades.read(level, host.footprint(), spec.slots(), spec.act(), kinds::contains);
    }

    static MultiblockDefinition.UpgradeSpec spec(FormedMachine machine) {
        return MultiblockTable.INSTANCE.get(machine.definition()).map(MultiblockDefinition::upgrades)
                .orElse(MultiblockDefinition.UpgradeSpec.DEFAULT);
    }

    private static MachinePanel.Upgrades upgradeBand(MachineHost machine) {
        MultiblockDefinition.UpgradeSpec spec = machine.upgradeSpec();
        if (spec.slots() == 0) return MachinePanel.Upgrades.NONE;
        // Share the search that actually determines a formed machine's effects. Opening a panel must not rescan
        // a large frame on every refresh or load a neighbouring chunk to describe a socket.
        var body = machine instanceof FormedHost f && f.machine() instanceof FormedMasterBlockEntity master ? master.body() : null;
        UpgradeSearch.Result r = body != null && body.upgrades() != null ? body.upgrades() : upgrades(machine);
        var fitted = fittings(machine, r.found());
        var rejected = fittings(machine, r.overGrade());
        // the grade the search used (#2602): the machine's act lifted by its cores' acts, not their reach
        int grade = body != null && body.upgrades() != null ? body.grade() : machine.level() instanceof ServerLevel level
                ? MachineUpgrades.grade(level, machine.footprint(), spec.act()) : spec.act();
        var examples = UpgradeTable.INSTANCE.examples(grade);
        var profile = machine instanceof FormedHost formed ? Fittings.of(formed.machine()) : null;
        var kinds = profile == null ? machine.upgradeKinds() : profile.accepts();
        // A localizable hover item travels with the accepted kind. The socket never becomes an inventory.
        var accepts = (kinds.isEmpty() ? examples.keySet() : kinds).stream().sorted().map(kind -> {
            var name = kindName(kind);
            if (profile != null && profile.serviceOnly().contains(kind))
                return (Component) Component.translatable("exile_core.machine.upgrade.linked_only", name);
            var block = examples.get(kind);
            if (block == null) return name;
            return (Component) name.copy().withStyle(s -> s.withHoverEvent(
                    new HoverEvent(HoverEvent.Action.SHOW_ITEM, new HoverEvent.ItemStackInfo(new ItemStack(block)))));
        }).toList();
        int budget = spec.slots();
        for (var f : r.found()) if (f.upgrade().effect().extender()) budget += UpgradeSearch.EXTENDER_SLOTS;
        int open = 0;
        if (r.found().size() < budget) {
            var pos = new BlockPos.MutableBlockPos();
            for (var site : r.open()) {
                pos.set(site.x(), site.y(), site.z());
                if (machine.level().isLoaded(pos) && machine.level().getBlockState(pos).canBeReplaced()) open++;
            }
        }
        return new MachinePanel.Upgrades(fitted, open, budget, grade, rejected, accepts);
    }

    private static Component kindName(String kind) {
        return Component.translatableWithFallback("exile_core.machine.upgrade." + kind, kind.replace('_', ' '));
    }

    private static List<MachinePanel.Fitted> fittings(MachineHost host, List<UpgradeSearch.Found> found) {
        var result = new ArrayList<MachinePanel.Fitted>();
        for (var fit : found) {
            BlockPos at = new BlockPos(fit.pos().x(), fit.pos().y(), fit.pos().z());
            if (!host.level().isLoaded(at)) continue;
            var block = host.level().getBlockState(at);
            if (block.isAir()) continue;
            var u = fit.upgrade();
            result.add(new MachinePanel.Fitted(new ItemStack(block.getBlock()), kindName(u.kind()), at, u.act(), effects(u.effect())));
            if (result.size() == MachinePanelCodec.MAX) break;
        }
        return List.copyOf(result);
    }

    static List<MachinePanel.Quantity> effects(UpgradeEffect e) {
        var lines = new ArrayList<MachinePanel.Quantity>(2);
        if (e.speed() != 0) lines.add(effect(Items.CLOCK, percent(e.speed()), "speed"));
        if (e.efficiency() != 0) lines.add(effect(Items.COAL, percent(e.efficiency()), "efficiency"));
        if (e.capacity() != 0) lines.add(effect(Items.BARREL, percent(e.capacity()), "capacity"));
        if (e.chambers() != 0) lines.add(effect(Items.FURNACE, "+" + e.chambers(), "processing"));
        if (e.yield() != 0) lines.add(effect(Items.GOLD_NUGGET, percent(e.yield()), "yield"));
        if (e.extender()) lines.add(effect(Items.CHAIN, "+" + UpgradeSearch.EXTENDER_SLOTS, "extender"));
        return List.copyOf(lines);
    }

    private static MachinePanel.Quantity effect(Item item, String value, String kind) {
        return new MachinePanel.Quantity(new ItemStack(item), Component.literal(value), kindName(kind));
    }

    private static String percent(double share) {
        long p = Math.round(share * 100);
        return (p > 0 ? "+" : "") + p + "%";
    }

    /** Resolve against current stock, even for a stale client or another player changing the same machine. */
    static boolean permitted(MachinePanel.Flow flow, Act msg) {
        var side = IN.equals(msg.arg()) ? flow.in() : OUT.equals(msg.arg()) ? flow.out() : List.<MachinePanel.Buffer>of();
        if (msg.value() < 0 || msg.value() >= side.size()) return false;
        var buffer = side.get(msg.value());
        return switch (msg.action()) {
            case TAKE -> buffer.allows(MachinePanel.Buffer.TAKE) && !buffer.stack().isEmpty();
            case PUT -> buffer.allows(MachinePanel.Buffer.PUT);
            case LOCK -> buffer.allows(MachinePanel.Buffer.LOCK);
            case ORDER -> buffer.allows(MachinePanel.Buffer.ORDER);
            case CRANK -> IN.equals(msg.arg()) && msg.value() == 0 && buffer.allows(MachinePanel.Buffer.STROKE);
            default -> false;
        };
    }

    static void accept(Show msg, RegistryAccess access) {
        // Ordinary refreshes never send an empty delta. Zero ends this ordered stream on unform or unload.
        if (msg.bands.mask() == 0) {
            received = null;
            onRemoved.run();
            return;
        }
        received = msg.bands.applyTo(received);
        onShow.accept(MachinePanelCodec.decode(access, received, msg.opens));
    }
}
