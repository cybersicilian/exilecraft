package com.cybersicilian.exile_core.multiblock;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import com.cybersicilian.exile_core.progress.Acts;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** An optional builder accepts a placement, never client-supplied block states, inventory or costs. */
public final class ConstructionOrders {
    private ConstructionOrders() {}

    public static volatile Consumer<Reply> onReply = reply -> {};
    private static int firstAct = Integer.MAX_VALUE;

    public static final String SHEET_PREFIX = "exileplan_";

    public static boolean allowed(ServerPlayer p, BlockPos pos) {
        var level = p.serverLevel();
        return level.isInWorldBounds(pos) && level.isLoaded(pos) && level.getWorldBorder().isWithinBounds(pos)
                && level.mayInteract(p, pos) && p.mayUseItemAt(pos, Direction.UP, ItemStack.EMPTY);
    }

    public static boolean canFire(ServerLevel level, String owner, BlockPos target) {
        var p = level.getServer().getPlayerList().getPlayerByName(owner);
        return p != null && p.serverLevel() == level && p.isAlive() && !p.isSpectator() && p.mayBuild()
                && Acts.of(p) >= firstAct && allowed(p, target) && level.getBlockState(target).isAir();
    }

    public static int firstAct() { return firstAct; }

    /** A stale-preview check only. The server independently resolves the frame and every material. */
    public static int layout(FrameGuide guide) {
        int choices = 0;
        for (var entry : guide.palette().entrySet())
            choices += entry.getKey().hashCode() ^ entry.getValue().chosen().hashCode();
        return 31 * guide.layers().hashCode() + choices;
    }

    public record Request(int ticket, ResourceLocation frame, GlobalPos site, Direction facing, int layout)
            implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "construction_order"));
        public static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of((buf, order) -> {
            buf.writeVarInt(order.ticket);
            buf.writeResourceLocation(order.frame);
            GlobalPos.STREAM_CODEC.encode(buf, order.site);
            buf.writeEnum(order.facing);
            buf.writeInt(order.layout);
        }, buf -> new Request(buf.readVarInt(), buf.readResourceLocation(), GlobalPos.STREAM_CODEC.decode(buf),
                buf.readEnum(Direction.class), buf.readInt()));

        @Override public Type<Request> type() { return TYPE; }
    }

    public enum Status { QUEUED, DENIED, RANGE, STALE, BLOCKED, BUSY, NOTHING, WORKING }

    public record Reply(int ticket, Status status, int jobs, int skipped) implements CustomPacketPayload {
        public static final Type<Reply> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "construction_reply"));
        public static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.of((buf, answer) -> {
            buf.writeVarInt(answer.ticket);
            buf.writeEnum(answer.status);
            buf.writeVarInt(answer.jobs);
            buf.writeVarInt(answer.skipped);
        }, buf -> new Reply(buf.readVarInt(), buf.readEnum(Status.class), buf.readVarInt(), buf.readVarInt()));

        @Override public Type<Reply> type() { return TYPE; }

        public void send(ServerPlayer player) { ToClient.send(player, this); }
    }

    public static void install(IEventBus bus, int act, BiConsumer<ServerPlayer, Request> submit) {
        firstAct = act;
        bus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional()
                .playToServer(Request.TYPE, Request.CODEC, (order, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p && ToClient.canReceive(p, Reply.TYPE)) submit.accept(p, order);
                }))
                .playToClient(Reply.TYPE, Reply.CODEC, (reply, ctx) -> ctx.enqueueWork(() -> onReply.accept(reply))));
    }
}
