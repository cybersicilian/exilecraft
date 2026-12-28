package com.cybersicilian.exile.compat.plan;

import com.cybersicilian.exile.compat.ExileCompat;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.progress.Acts;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

/** Direct shares carry a reference. Only acceptance can make an independent copy, never a construction order. */
public final class BlueprintSharing {
    private BlueprintSharing() {}

    public enum Action { OFFER, ACCEPT, DECLINE }
    public enum Result { SENT, RECEIVED, PENDING, SAVED, OPEN, DECLINED, GONE, UNAVAILABLE, ALREADY, BUSY, LOCKED, FULL }
    private static final Map<ServerPlayer, Integer> NEXT = new WeakHashMap<>();

    /** For OFFER the UUID identifies an online recipient. For answers it identifies an entry in the caller's inbox. */
    public record Request(Action action, UUID target, ResourceLocation design) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, "share_blueprint"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of((b, r) -> {
            b.writeEnum(r.action);
            b.writeUUID(r.target);
            b.writeResourceLocation(r.design);
        }, b -> new Request(b.readEnum(Action.class), b.readUUID(), b.readResourceLocation()));
        @Override public Type<Request> type() { return TYPE; }
    }

    record Offer(UUID token, UUID sender, String from, ResourceLocation design, String name) {}

    public record Notice(Result result, UUID token, UUID sender, String player, ResourceLocation design, String name)
            implements CustomPacketPayload {
        public static final Type<Notice> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, "blueprint_notice"));
        static final StreamCodec<FriendlyByteBuf, Notice> CODEC = StreamCodec.of((b, n) -> {
            b.writeEnum(n.result);
            b.writeUUID(n.token);
            b.writeUUID(n.sender);
            b.writeUtf(n.player, 64);
            b.writeResourceLocation(n.design);
            b.writeUtf(n.name, Design.NAME);
        }, b -> new Notice(b.readEnum(Result.class), b.readUUID(), b.readUUID(), b.readUtf(64),
                b.readResourceLocation(), b.readUtf(Design.NAME)));
        @Override public Type<Notice> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        IPayloadHandler<Notice> receive = FMLEnvironment.dist == Dist.CLIENT
                ? (msg, ctx) -> ctx.enqueueWork(() -> com.cybersicilian.exile.compat.plan.client.PlanPreview.receive(msg))
                : (msg, ctx) -> {};
        event.registrar("1").optional()
                .playToClient(Notice.TYPE, Notice.CODEC, receive)
                .playToServer(Request.TYPE, Request.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p && p.connection.hasChannel(Notice.TYPE))
                        PacketDistributor.sendToPlayer(p, handle(p, msg));
                }));
    }

    static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && Acts.of(p) >= DroneOrders.FIRST_ACT && !p.isSpectator())
            sync(p, DesignLibrary.of(p));
    }

    static void sync(ServerPlayer p, DesignLibrary lib) {
        if (p.connection == null || !p.connection.hasChannel(Notice.TYPE)) return;
        for (var pending : lib.inbox()) PacketDistributor.sendToPlayer(p, notice(Result.PENDING, pending));
    }

    private static Notice notice(Result result, Offer offer) {
        return new Notice(result, offer.token, offer.sender, offer.from, offer.design, offer.name);
    }

    private static Notice reply(Result result, UUID token) {
        return new Notice(result, token, token, "", PlanNetwork.NONE, "");
    }

    private static Notice handle(ServerPlayer p, Request msg) {
        int act = Acts.of(p);
        if (act < DroneOrders.FIRST_ACT || !p.isAlive() || p.isSpectator()) return reply(Result.LOCKED, msg.target);
        if (msg.action != Action.OFFER) return answer(p, msg.target, msg.action == Action.ACCEPT, act);
        if (p.tickCount < NEXT.getOrDefault(p, 0)) return reply(Result.BUSY, msg.target);
        NEXT.put(p, p.tickCount + 20);
        var recipient = p.server.getPlayerList().getPlayer(msg.target);
        if (recipient == null || !recipient.connection.hasChannel(Notice.TYPE)) return reply(Result.UNAVAILABLE, msg.target);
        Notice result = offer(p, recipient, msg.design, act, Acts.of(recipient));
        if (result.result != Result.RECEIVED) return result;
        PacketDistributor.sendToPlayer(recipient, result);
        return new Notice(Result.SENT, result.token, recipient.getUUID(), recipient.getGameProfile().getName(),
                result.design, result.name);
    }

    private static boolean unlocked(ResourceLocation design, int act) {
        return act >= DroneOrders.FIRST_ACT && (Design.personal(design)
                || MultiblockTable.INSTANCE.get(design).filter(def -> def.act() <= act).isPresent());
    }

    static Notice offer(ServerPlayer from, ServerPlayer to, ResourceLocation id, int sourceAct, int targetAct) {
        if (from.getUUID().equals(to.getUUID()) || from.server != to.server || from.isSpectator() || to.isSpectator())
            return reply(Result.UNAVAILABLE, to.getUUID());
        if (!unlocked(id, sourceAct) || !unlocked(id, targetAct)) return reply(Result.LOCKED, to.getUUID());
        String name = Design.personal(id) ? DesignLibrary.of(from).name(id) : Design.clean(id.getPath().replace('_', ' '));
        if (name == null) return reply(Result.UNAVAILABLE, to.getUUID());
        var offer = new Offer(UUID.randomUUID(), from.getUUID(), from.getGameProfile().getName(), id, name);
        var result = DesignLibrary.of(to).offer(offer);
        if (result != Result.RECEIVED) return reply(result, to.getUUID());
        return notice(Result.RECEIVED, offer);
    }

    static Notice answer(ServerPlayer receiver, UUID token, boolean accept, int act) {
        var library = DesignLibrary.of(receiver);
        var offer = library.find(token);
        if (offer == null) return reply(Result.GONE, token);
        if (accept && (!unlocked(offer.design, act) || Design.personal(offer.design) && !receiver.mayBuild())) return reply(Result.LOCKED, token);
        library.dismiss(token);
        if (!accept) return notice(Result.DECLINED, offer);
        if (!Design.personal(offer.design)) return notice(Result.OPEN, offer);
        // The sender may have disconnected. An edit/delete invalidates the reference, never substitutes a new design.
        var bytes = DesignLibrary.of(receiver.server, offer.sender).bytes(offer.design);
        var copy = bytes == null ? null : DesignData.decode(Design.fresh(), bytes);
        if (copy == null) return reply(Result.GONE, token);
        PlanNetwork.store(receiver, PlanNetwork.NONE, copy);
        return new Notice(Result.SAVED, token, offer.sender, offer.from, copy.id(), copy.name());
    }
}
