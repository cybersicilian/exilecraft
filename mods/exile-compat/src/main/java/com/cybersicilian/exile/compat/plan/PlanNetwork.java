package com.cybersicilian.exile.compat.plan;

import com.cybersicilian.exile.compat.ExileCompat;
import com.cybersicilian.exile_core.progress.Acts;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

/** The client edits with references to its hotbar or an existing design. All states come from the server. */
public final class PlanNetwork {
    private static final String KEY = "exile_compat:designs";
    private static final Map<ServerPlayer, GlobalPos> CORNERS = new WeakHashMap<>();
    public static final ResourceLocation NONE = ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, "new");
    public enum Action { LIST, FIRST, SECOND, SAVE, REMOVE }
    public enum Result { LIST, BENCH, SAVED, REMOVED, FULL, INVALID, RANGE, LOCKED, CHANGED }

    private PlanNetwork() {}

    public record Request(Action action, GlobalPos site, ResourceLocation id, String name, String grid, List<ResourceLocation> hotbar)
            implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, "draft"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of((b, r) -> {
            b.writeEnum(r.action);
            GlobalPos.STREAM_CODEC.encode(b, r.site);
            b.writeResourceLocation(r.id);
            b.writeUtf(r.name, Design.NAME);
            b.writeUtf(r.grid, Design.VOLUME);
            b.writeCollection(r.hotbar, (out, id) -> out.writeResourceLocation(id));
        }, b -> new Request(b.readEnum(Action.class), GlobalPos.STREAM_CODEC.decode(b), b.readResourceLocation(),
                b.readUtf(Design.NAME), b.readUtf(Design.VOLUME),
                b.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, 9), FriendlyByteBuf::readResourceLocation)));
        @Override public Type<Request> type() { return TYPE; }
    }

    public record Library(Result result, GlobalPos site, ResourceLocation selected, CompoundTag data) implements CustomPacketPayload {
        public static final Type<Library> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, "designs"));
        static final StreamCodec<FriendlyByteBuf, Library> CODEC = StreamCodec.of((b, r) -> {
            b.writeEnum(r.result);
            GlobalPos.STREAM_CODEC.encode(b, r.site);
            b.writeResourceLocation(r.selected);
            b.writeNbt(r.data);
        }, b -> new Library(b.readEnum(Result.class), GlobalPos.STREAM_CODEC.decode(b), b.readResourceLocation(), b.readNbt()));
        @Override public Type<Library> type() { return TYPE; }

        public List<Design> designs() {
            List<Design> out = new ArrayList<>();
            for (Tag t : data.getList(KEY, Tag.TAG_COMPOUND)) {
                Design d = Design.read((CompoundTag) t);
                if (d != null) out.add(d);
            }
            return out;
        }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        IPayloadHandler<Library> receive = FMLEnvironment.dist == Dist.CLIENT
                ? (msg, ctx) -> ctx.enqueueWork(() -> com.cybersicilian.exile.compat.plan.client.PlanPreview.receive(msg))
                : (msg, ctx) -> {};
        event.registrar("1").optional()
                .playToClient(Library.TYPE, Library.CODEC, receive)
                .playToServer(Request.TYPE, Request.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p && p.connection.hasChannel(Library.TYPE)) {
                        Library result = handle(p, msg, Acts.of(p));
                        if (result != null) PacketDistributor.sendToPlayer(p, result);
                    }
                }));
    }

    static void open(ServerPlayer p, BlockPos pos) {
        if (p.connection.hasChannel(Library.TYPE)) PacketDistributor.sendToPlayer(p,
                reply(p, Acts.of(p) >= DroneOrders.FIRST_ACT ? Result.BENCH : Result.LOCKED,
                        GlobalPos.of(p.level().dimension(), pos), NONE));
    }

    private static ListTag saved(ServerPlayer p) {
        return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getList(KEY, Tag.TAG_COMPOUND);
    }

    private static int index(ListTag list, ResourceLocation id) {
        for (int i = 0; i < list.size(); i++) if (list.getCompound(i).getString("Id").equals(id.toString())) return i;
        return -1;
    }

    static Design get(ServerPlayer p, ResourceLocation id) {
        ListTag list = saved(p);
        int at = index(list, id);
        return at < 0 ? null : Design.read(list.getCompound(at));
    }

    private static Library reply(ServerPlayer p, Result result, GlobalPos pos, ResourceLocation id) {
        return reply(p, result, pos, id, result != Result.LOCKED);
    }

    private static Library reply(ServerPlayer p, Result result, GlobalPos pos, ResourceLocation id, boolean include) {
        var data = new CompoundTag();
        if (include) data.put(KEY, saved(p).copy());
        return new Library(result, pos, id, data);
    }

    static Library handle(ServerPlayer p, Request req, int act) {
        GlobalPos site = req.site;
        if (act < DroneOrders.FIRST_ACT || !p.isAlive() || p.isSpectator())
            return reply(p, req.action == Action.LIST ? Result.LIST : Result.LOCKED, site, NONE, false);
        if (req.action == Action.LIST) return reply(p, Result.LIST, site, NONE);
        if (req.action == Action.FIRST) CORNERS.remove(p);
        ListTag list = saved(p);
        int at = index(list, req.id);
        boolean update = req.action == Action.SAVE || req.action == Action.REMOVE;
        if (update && !req.id.equals(NONE) && at < 0) return reply(p, Result.CHANGED, site, NONE);
        if (req.action != Action.REMOVE && (!update || at < 0) && list.size() >= Design.LIMIT)
            return reply(p, Result.FULL, site, NONE);
        BlockPos pos = site.pos();
        if (!p.mayBuild() || !p.level().dimension().equals(site.dimension()) || !p.canInteractWithBlock(pos, 0)
                || !DroneOrders.allowed(p, pos)) return reply(p, Result.RANGE, site, NONE);
        Design design = null;
        if (update) {
            if (!p.level().getBlockState(pos).is(Plans.BENCH.get())) return reply(p, Result.RANGE, site, NONE);
            if (req.action == Action.SAVE) {
                if (req.grid.length() != Design.VOLUME || req.hotbar.size() != 9) return reply(p, Result.INVALID, site, NONE);
                var old = get(p, req.id);
                BlockState[] palette = new BlockState[128];
                for (int i = 0; i < 9; i++) {
                    var stack = p.getInventory().getItem(i);
                    if (!net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(req.hotbar.get(i)))
                        return reply(p, Result.CHANGED, site, NONE);
                    if (!stack.isEmpty() && stack.getItem() instanceof BlockItem item) palette['!' + i] = item.getBlock().defaultBlockState();
                }
                if (old != null) for (int i = 0; i < old.states().size(); i++) palette[Design.SYMBOLS.charAt(i)] = old.states().get(i);
                if (req.grid.chars().anyMatch(c -> c != ' ' && (c >= palette.length || palette[c] == null)))
                    return reply(p, Result.INVALID, site, NONE);
                design = Design.create(req.name, Design.SIDE, Design.SIDE, Design.SIDE,
                        cell -> palette[req.grid.charAt(offset(cell.getX(), cell.getY(), cell.getZ()))]);
            } else if (at < 0) return reply(p, Result.CHANGED, site, NONE);
        } else if (req.action == Action.FIRST) {
            CORNERS.put(p, site);
            return null;
        } else {
            GlobalPos start = CORNERS.remove(p);
            if (start == null || !start.dimension().equals(site.dimension())) return reply(p, Result.RANGE, site, NONE);
            BlockPos a = start.pos();
            if (!fits(a, pos)) return reply(p, Result.RANGE, site, NONE);
            BlockPos min = new BlockPos(Math.min(a.getX(), pos.getX()), Math.min(a.getY(), pos.getY()), Math.min(a.getZ(), pos.getZ()));
            for (var cell : BlockPos.betweenClosed(a, pos)) if (!DroneOrders.allowed(p, cell))
                return reply(p, Result.RANGE, site, NONE);
            design = Design.create("", Math.abs(a.getX() - pos.getX()) + 1, Math.abs(a.getY() - pos.getY()) + 1,
                    Math.abs(a.getZ() - pos.getZ()) + 1, cell -> p.level().getBlockState(min.offset(cell)));
        }
        if (design == null && req.action != Action.REMOVE) return reply(p, Result.INVALID, site, NONE);
        if (update && at >= 0) list.remove(at);
        if (design != null) list.add(0, design.save());
        var persisted = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        persisted.put(KEY, list);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        // Same acquisition criterion as a MineTorio blueprint. The separate Warden prerequisite still applies.
        if (design != null) {
            var goal = p.server.getAdvancements().get(ResourceLocation.parse("exile_core:engineering/blueprint"));
            if (goal != null && goal.value().criteria().containsKey("c0")) p.getAdvancements().award(goal, "c0");
        }
        return reply(p, design == null ? Result.REMOVED : Result.SAVED, site, design == null ? NONE : design.id());
    }

    public static int offset(int x, int y, int z) { return (y * Design.SIDE + z) * Design.SIDE + x; }

    public static boolean fits(BlockPos a, BlockPos b) {
        return Math.abs(a.getX() - b.getX()) < Design.SIDE && Math.abs(a.getY() - b.getY()) < Design.SIDE
                && Math.abs(a.getZ() - b.getZ()) < Design.SIDE;
    }
}
