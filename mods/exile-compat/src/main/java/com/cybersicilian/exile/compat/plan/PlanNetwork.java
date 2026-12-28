package com.cybersicilian.exile.compat.plan;

import com.cybersicilian.exile.compat.ExileCompat;
import com.cybersicilian.exile.compat.plan.DesignTransfer.Mode;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.multiblock.BlueprintLabel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

/** Browse names only. A request for geometry always resolves in the sender's own library. */
public final class PlanNetwork {
    private static final Map<ServerPlayer, GlobalPos> CORNERS = new WeakHashMap<>();
    private static final Map<ServerPlayer, DesignTransfer.Inbox> UPLOADS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Capture> CAPTURES = new WeakHashMap<>();
    public static final ResourceLocation NONE = ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, "new");
    public enum Action { LIST, OPEN, FIRST, SECOND, REMOVE }
    public enum Result { LIST, BENCH, SAVED, REMOVED, INVALID, RANGE, LOCKED, CHANGED, BUSY, COPYING, TOO_LARGE, PARTIAL }

    private PlanNetwork() {}

    public record Request(Action action, GlobalPos site, ResourceLocation id) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, "draft_v2"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of((b, r) -> {
            b.writeEnum(r.action);
            GlobalPos.STREAM_CODEC.encode(b, r.site);
            b.writeResourceLocation(r.id);
        }, b -> new Request(b.readEnum(Action.class), GlobalPos.STREAM_CODEC.decode(b), b.readResourceLocation()));
        @Override public Type<Request> type() { return TYPE; }
    }

    public record Title(ResourceLocation id, String name) {}

    public record Library(Result result, GlobalPos site, ResourceLocation selected, int start, boolean last, List<Title> rows)
            implements CustomPacketPayload {
        public static final Type<Library> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, "designs_v2"));
        static final int BATCH = 128;
        static final StreamCodec<FriendlyByteBuf, Library> CODEC = StreamCodec.of((b, r) -> {
            b.writeEnum(r.result);
            GlobalPos.STREAM_CODEC.encode(b, r.site);
            b.writeResourceLocation(r.selected);
            b.writeVarInt(r.start);
            b.writeBoolean(r.last);
            b.writeCollection(r.rows, (out, t) -> {
                out.writeResourceLocation(t.id);
                out.writeUtf(t.name, Design.NAME);
            });
        }, b -> new Library(b.readEnum(Result.class), GlobalPos.STREAM_CODEC.decode(b), b.readResourceLocation(),
                b.readVarInt(), b.readBoolean(), b.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, BATCH),
                in -> new Title(in.readResourceLocation(), in.readUtf(Design.NAME)))));
        @Override public Type<Library> type() { return TYPE; }
    }

    public record Label(ResourceLocation id, BlueprintLabel value) {}

    /** Optional companion to the title list. A client may update one of its own rows at a time. */
    public record Labels(List<Label> rows) implements CustomPacketPayload {
        public static final Type<Labels> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, "blueprint_labels"));
        static final StreamCodec<FriendlyByteBuf, Labels> CODEC = StreamCodec.of((b, r) -> b.writeCollection(r.rows, (out, e) -> {
            out.writeResourceLocation(e.id);
            out.writeUtf(e.value.folder(), BlueprintLabel.MAX_FOLDER);
            out.writeResourceLocation(e.value.icon());
            out.writeBoolean(e.value.starred());
        }), b -> new Labels(b.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, Library.BATCH),
                in -> new Label(in.readResourceLocation(), new BlueprintLabel(in.readUtf(BlueprintLabel.MAX_FOLDER),
                        in.readResourceLocation(), in.readBoolean())))));
        @Override public Type<Labels> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        BlueprintSharing.register(event);
        IPayloadHandler<Library> receive = FMLEnvironment.dist == Dist.CLIENT
                ? (msg, ctx) -> ctx.enqueueWork(() -> com.cybersicilian.exile.compat.plan.client.PlanPreview.receive(msg))
                : (msg, ctx) -> {};
        event.registrar("1").optional()
                .playToClient(Library.TYPE, Library.CODEC, receive)
                .playBidirectional(Labels.TYPE, Labels.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) {
                        if (msg.rows.size() != 1 || !eligible(p, Acts.of(p)) || !p.connection.hasChannel(Labels.TYPE)) return;
                        var row = msg.rows.getFirst();
                        boolean saved = DesignLibrary.of(p).file(row.id, row.value);
                        PacketDistributor.sendToPlayer(p, saved ? msg : new Labels(List.of()));
                    } else if (FMLEnvironment.dist == Dist.CLIENT)
                        com.cybersicilian.exile.compat.plan.client.PlanPreview.receive(msg);
                }))
                .playBidirectional(DesignTransfer.TYPE, DesignTransfer.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) {
                        if (p.connection.hasChannel(Library.TYPE)) send(p, upload(p, msg, Acts.of(p)));
                    } else if (FMLEnvironment.dist == Dist.CLIENT)
                        com.cybersicilian.exile.compat.plan.client.PlanPreview.receive(msg);
                }))
                .playToServer(Request.TYPE, Request.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p && p.connection.hasChannel(Library.TYPE))
                        send(p, handle(p, msg, Acts.of(p)));
                }));
    }

    private static void send(ServerPlayer p, Library result) {
        if (result != null) PacketDistributor.sendToPlayer(p, result);
    }

    private static Library reply(Result result, GlobalPos site, ResourceLocation id) {
        return new Library(result, site, id, 0, true, List.of());
    }

    static void open(ServerPlayer p, BlockPos pos) {
        if (p.connection.hasChannel(Library.TYPE)) send(p, reply(Acts.of(p) >= DroneOrders.FIRST_ACT ? Result.BENCH : Result.LOCKED,
                GlobalPos.of(p.level().dimension(), pos), NONE));
    }

    private static boolean eligible(ServerPlayer p, int act) {
        return act >= DroneOrders.FIRST_ACT && p.isAlive() && !p.isSpectator();
    }

    private static boolean reachable(ServerPlayer p, GlobalPos site) {
        return p.mayBuild() && p.level().dimension().equals(site.dimension()) && p.canInteractWithBlock(site.pos(), 0)
                && DroneOrders.allowed(p, site.pos());
    }

    static Library handle(ServerPlayer p, Request req, int act) {
        GlobalPos site = req.site;
        if (!eligible(p, act)) return reply(req.action == Action.LIST ? Result.LIST : Result.LOCKED, site, NONE);
        var lib = DesignLibrary.of(p);
        if (req.action == Action.LIST) {
            BlueprintSharing.sync(p, act);
            List<Title> titles = lib.titles();
            if (p.connection != null && p.connection.hasChannel(Labels.TYPE)) {
                for (int i = 0; i < titles.size(); i += Library.BATCH) {
                    var batch = titles.subList(i, Math.min(i + Library.BATCH, titles.size()));
                    var labels = batch.stream().map(t -> new Label(t.id, lib.label(t.id))).toList();
                    PacketDistributor.sendToPlayer(p, new Labels(labels));
                }
            }
            int start = 0;
            while (titles.size() - start > Library.BATCH) {
                send(p, new Library(Result.LIST, site, NONE, start, false, titles.subList(start, start + Library.BATCH)));
                start += Library.BATCH;
            }
            return new Library(Result.LIST, site, NONE, start, true, titles.subList(start, titles.size()));
        }
        if (req.action == Action.OPEN) {
            byte[] data = lib.bytes(req.id);
            if (data == null) return reply(Result.CHANGED, site, req.id);
            DesignTransfer.send(Mode.OPEN, site, req.id, data, msg -> PacketDistributor.sendToPlayer(p, msg));
            return null;
        }
        if (req.action == Action.FIRST) CORNERS.remove(p);
        if (!reachable(p, site)) return reply(Result.RANGE, site, NONE);
        if (req.action == Action.REMOVE) {
            if (!p.level().getBlockState(site.pos()).is(Plans.BENCH.get())) return reply(Result.RANGE, site, NONE);
            if (!lib.contains(req.id)) return reply(Result.CHANGED, site, NONE);
            lib.remove(req.id);
            return reply(Result.REMOVED, site, NONE);
        }
        if (CAPTURES.containsKey(p)) return reply(Result.BUSY, site, NONE);
        if (req.action == Action.FIRST) {
            CORNERS.put(p, site);
            return null;
        }
        GlobalPos start = CORNERS.remove(p);
        if (start == null || !start.dimension().equals(site.dimension())) return reply(Result.RANGE, site, NONE);
        if (!fits(start.pos(), site.pos())) return reply(Result.TOO_LARGE, site, NONE);
        Capture scan = new Capture(start.pos(), site);
        var result = scan.step(p);
        if (result != null) return result;
        CAPTURES.put(p, scan);
        return reply(Result.COPYING, site, NONE);
    }

    static Library upload(ServerPlayer p, DesignTransfer msg, int act) {
        GlobalPos site = msg.site();
        if (msg.mode() == Mode.OPEN || !eligible(p, act) || !p.mayBuild()) {
            UPLOADS.remove(p);
            return reply(Result.LOCKED, site, NONE);
        }
        var design = UPLOADS.computeIfAbsent(p, ignored -> new DesignTransfer.Inbox()).accept(msg);
        if (!msg.last()) return null;
        UPLOADS.remove(p);
        if (design == null) return reply(Result.INVALID, site, NONE);
        // Imported plans always get a fresh ID. They cannot replace an existing revision or place anything.
        if (msg.mode() == Mode.IMPORT) return save(p, site, NONE, design);
        if (!reachable(p, site) || !p.level().getBlockState(site.pos()).is(Plans.BENCH.get()))
            return reply(Result.RANGE, site, NONE);
        var palette = new HashSet<BlockState>();
        if (!msg.id().equals(NONE)) {
            var old = DesignLibrary.of(p).get(msg.id());
            if (old == null) return reply(Result.CHANGED, site, NONE);
            palette.addAll(old.states());
        }
        for (int i = 0; i < 9; i++) {
            var stack = p.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.getItem() instanceof BlockItem item) palette.add(item.getBlock().defaultBlockState());
        }
        if (!palette.containsAll(design.states())) return reply(Result.CHANGED, site, NONE);
        return save(p, site, msg.id(), design);
    }

    private static Library save(ServerPlayer p, GlobalPos site, ResourceLocation old, Design design) {
        if (design == null) return reply(Result.INVALID, site, NONE);
        store(p, old, design);
        return reply(Result.SAVED, site, design.id());
    }

    static void store(ServerPlayer p, ResourceLocation old, Design design) {
        var lib = DesignLibrary.of(p);
        lib.put(design, old);
        lib.remove(old);
        var goal = p.server.getAdvancements().get(ResourceLocation.parse("exile_core:engineering/blueprint"));
        if (goal != null && goal.value().criteria().containsKey("c0")) p.getAdvancements().award(goal, "c0");
    }

    public static boolean fits(BlockPos a, BlockPos b) {
        return Design.fits(Math.abs(a.getX() - b.getX()) + 1, Math.abs(a.getY() - b.getY()) + 1,
                Math.abs(a.getZ() - b.getZ()) + 1);
    }

    static void tick(ServerPlayer p) {
        var scan = CAPTURES.get(p);
        if (scan == null) return;
        var result = !eligible(p, Acts.of(p)) || !p.mayBuild() || scan.site.dimension() != p.level().dimension()
                ? reply(Result.RANGE, scan.site, NONE) : scan.step(p);
        if (result != null) {
            CAPTURES.remove(p);
            send(p, result);
        }
    }

    /** Only walk loaded, permitted cells. A failed scan never publishes a partial design. */
    private static final class Capture {
        final GlobalPos site;
        final BlockPos min;
        final int w, d, volume;
        final Design.Builder builder;
        int at, omitted;

        Capture(BlockPos a, GlobalPos site) {
            this.site = site;
            var b = site.pos();
            min = new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
            w = Math.abs(a.getX() - b.getX()) + 1;
            d = Math.abs(a.getZ() - b.getZ()) + 1;
            int h = Math.abs(a.getY() - b.getY()) + 1;
            volume = w * h * d;
            builder = new Design.Builder(w, h, d);
        }

        Library step(ServerPlayer p) {
            int end = Math.min(at + 4096, volume);
            for (; at < end; at++) {
                int x = at % w, y = at / w / d, z = at / w % d;
                BlockPos pos = min.offset(x, y, z);
                if (!DroneOrders.allowed(p, pos)) return reply(Result.RANGE, site, NONE);
                var state = p.level().getBlockState(pos);
                if (state.isAir()) continue;
                if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED))
                    state = state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, false);
                if (!Design.supported(state)) { omitted++; continue; }
                if (!builder.add(x, y, z, state)) return reply(Result.TOO_LARGE, site, NONE);
            }
            if (at < volume) return null;
            var result = save(p, site, NONE, builder.finish(Design.fresh(), ""));
            if (omitted == 0 || result.result != Result.SAVED) return result;
            return new Library(Result.PARTIAL, site, result.selected, omitted, true, List.of());
        }
    }
}
