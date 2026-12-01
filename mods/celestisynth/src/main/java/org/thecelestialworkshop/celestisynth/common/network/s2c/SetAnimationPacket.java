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

/** Client asks the server to play an animation on its own player for everyone tracking it. */
public record SetAnimationPacket(int layerIndex, ResourceLocation animId) implements CustomPacketPayload {
    public static final Type<SetAnimationPacket> TYPE = new Type<>(Celestisynth.prefix("set_animation"));
    public static final StreamCodec<ByteBuf, SetAnimationPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SetAnimationPacket::layerIndex, ResourceLocation.STREAM_CODEC, SetAnimationPacket::animId,
            SetAnimationPacket::new);

    @Override
    public Type<SetAnimationPacket> type() {
        return TYPE;
    }
}
