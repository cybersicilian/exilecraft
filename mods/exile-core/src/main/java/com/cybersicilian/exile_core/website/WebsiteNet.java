package com.cybersicilian.exile_core.website;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The browser secret never crosses the game connection. Only acknowledge the requesting player's digest. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class WebsiteNet {
    private WebsiteNet() {}

    public record Request(String proof) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "website_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (b, r) -> b.writeUtf(r.proof, 64), b -> new Request(b.readUtf(64)));
        @Override public Type<Request> type() { return TYPE; }
    }

    public record Ready(String proof, boolean accepted) implements CustomPacketPayload {
        public static final Type<Ready> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "website_ready"));
        static final StreamCodec<FriendlyByteBuf, Ready> CODEC = StreamCodec.of(
                (b, r) -> { b.writeUtf(r.proof, 64); b.writeBoolean(r.accepted); },
                b -> new Ready(b.readUtf(64), b.readBoolean()));
        @Override public Type<Ready> type() { return TYPE; }
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToServer(Request.TYPE, Request.CODEC, (r, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player && ToClient.canReceive(player, Ready.TYPE)
                    && r.proof.matches("[0-9a-f]{64}")) WebsiteCommand.request(player, r.proof);
        }));
        if (FMLEnvironment.dist.isClient()) {
            registrar.playToClient(Ready.TYPE, Ready.CODEC, (r, ctx) -> ctx.enqueueWork(() ->
                    com.cybersicilian.exile_core.website.client.WebsiteButton.receive(r)));
        } else registrar.playToClient(Ready.TYPE, Ready.CODEC, (r, ctx) -> {});
    }
}
