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

/** Client asks the server to shake every client's screen. */
public record ShakeScreenForAllPacket(UUID playerId, int duration, int fadeOutStart, float intensity) implements CustomPacketPayload {
    public static final Type<ShakeScreenForAllPacket> TYPE = new Type<>(Celestisynth.prefix("shake_screen_for_all"));
    public static final StreamCodec<ByteBuf, ShakeScreenForAllPacket> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, ShakeScreenForAllPacket::playerId, ByteBufCodecs.VAR_INT, ShakeScreenForAllPacket::duration,
            ByteBufCodecs.VAR_INT, ShakeScreenForAllPacket::fadeOutStart, ByteBufCodecs.FLOAT, ShakeScreenForAllPacket::intensity,
            ShakeScreenForAllPacket::new);

    @Override
    public Type<ShakeScreenForAllPacket> type() {
        return TYPE;
    }
}
