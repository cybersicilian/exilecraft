package org.thecelestialworkshop.celestisynth.common.network.s2c;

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

/** Server tells clients to shake the screen of the given player. */
public record ShakeScreenToAllPacket(UUID playerId, int duration, int fadeOutStart, float intensity) implements CustomPacketPayload {
    public static final Type<ShakeScreenToAllPacket> TYPE = new Type<>(Celestisynth.prefix("shake_screen_to_all"));
    public static final StreamCodec<ByteBuf, ShakeScreenToAllPacket> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, ShakeScreenToAllPacket::playerId, ByteBufCodecs.VAR_INT, ShakeScreenToAllPacket::duration,
            ByteBufCodecs.VAR_INT, ShakeScreenToAllPacket::fadeOutStart, ByteBufCodecs.FLOAT, ShakeScreenToAllPacket::intensity,
            ShakeScreenToAllPacket::new);

    @Override
    public Type<ShakeScreenToAllPacket> type() {
        return TYPE;
    }
}
