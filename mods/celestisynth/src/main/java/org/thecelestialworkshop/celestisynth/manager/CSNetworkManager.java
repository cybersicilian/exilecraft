package org.thecelestialworkshop.celestisynth.manager;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.thecelestialworkshop.celestisynth.client.network.CSClientPayloads;
import org.thecelestialworkshop.celestisynth.common.network.c2s.ShakeScreenForAllPacket;
import org.thecelestialworkshop.celestisynth.common.network.c2s.UpdateAnimationToAllPacket;
import org.thecelestialworkshop.celestisynth.common.network.c2s.UpdateParticlePacket;
import org.thecelestialworkshop.celestisynth.common.network.s2c.*;

/** Payload registration and send helpers. Packet class names are upstream's (their c2s/s2c folders are swapped upstream). */
public final class CSNetworkManager {
    private CSNetworkManager() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(SetAnimationPacket.TYPE, SetAnimationPacket.STREAM_CODEC, CSNetworkManager::onSetAnimation);
        registrar.playToServer(ShakeScreenForAllPacket.TYPE, ShakeScreenForAllPacket.STREAM_CODEC, (p, ctx) ->
                sendToAll(new ShakeScreenToAllPacket(p.playerId(), p.duration(), p.fadeOutStart(), p.intensity())));
        registrar.playToServer(UpdateParticlePacket.TYPE, UpdateParticlePacket.STREAM_CODEC, (p, ctx) ->
                sendToAll(new UpdateGroupedParticlePacket(p.particle(), p.particle().getOverrideLimiter(), p.x(), p.y(), p.z(), 0, 0, 0, p.xSpeed(), p.ySpeed(), p.zSpeed(), 1)));

        registrar.playToClient(ChangeCameraTypePacket.TYPE, ChangeCameraTypePacket.STREAM_CODEC, (p, ctx) -> CSClientPayloads.changeCamera(p));
        registrar.playToClient(ShakeScreenToAllPacket.TYPE, ShakeScreenToAllPacket.STREAM_CODEC, (p, ctx) -> CSClientPayloads.shakeScreen(p));
        registrar.playToClient(UpdateGroupedParticlePacket.TYPE, UpdateGroupedParticlePacket.STREAM_CODEC, (p, ctx) -> CSClientPayloads.groupedParticle(p));
        registrar.playToClient(UpdateAnimationToAllPacket.TYPE, UpdateAnimationToAllPacket.STREAM_CODEC, (p, ctx) -> CSClientPayloads.animation(p));
        registrar.playToClient(EntityStatePacket.TYPE, EntityStatePacket.STREAM_CODEC, (p, ctx) -> CSClientPayloads.entityState(p));
    }

    private static void onSetAnimation(SetAnimationPacket p, IPayloadContext ctx) {
        if (ctx.player() instanceof ServerPlayer sender) {
            sendToPlayersNearbyAndSelf(new UpdateAnimationToAllPacket(p.layerIndex(), sender.getId(), p.animId()), sender);
        }
    }

    public static void sendToServer(CustomPacketPayload message) {
        PacketDistributor.sendToServer(message);
    }

    public static void sendToPlayer(CustomPacketPayload message, ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, message);
    }

    public static void sendToPlayersNearby(CustomPacketPayload message, Entity entity) {
        PacketDistributor.sendToPlayersTrackingEntity(entity, message);
    }

    public static void sendToPlayersNearbyAndSelf(CustomPacketPayload message, Entity entity) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, message);
    }

    public static void sendToAll(CustomPacketPayload message) {
        PacketDistributor.sendToAllPlayers(message);
    }
}
