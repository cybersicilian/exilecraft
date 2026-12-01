package org.thecelestialworkshop.celestisynth.common.network.c2s;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.thecelestialworkshop.celestisynth.Celestisynth;

import java.util.UUID;

/** Server tells clients to play an animation on a player's layer (upstream's name kept). */
public record UpdateAnimationToAllPacket(int layerIndex, int playerId, ResourceLocation animId) implements CustomPacketPayload {
    public static final Type<UpdateAnimationToAllPacket> TYPE = new Type<>(Celestisynth.prefix("update_animation_to_all"));
    public static final StreamCodec<ByteBuf, UpdateAnimationToAllPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, UpdateAnimationToAllPacket::layerIndex, ByteBufCodecs.VAR_INT, UpdateAnimationToAllPacket::playerId,
            ResourceLocation.STREAM_CODEC, UpdateAnimationToAllPacket::animId, UpdateAnimationToAllPacket::new);

    @Override
    public Type<UpdateAnimationToAllPacket> type() {
        return TYPE;
    }
}
