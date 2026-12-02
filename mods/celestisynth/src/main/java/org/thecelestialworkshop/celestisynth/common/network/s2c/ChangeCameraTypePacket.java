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

/** Server tells a client to switch camera type. */
public record ChangeCameraTypePacket(int playerTarget, int enumID) implements CustomPacketPayload {
    public static final Type<ChangeCameraTypePacket> TYPE = new Type<>(Celestisynth.prefix("change_camera_type"));
    public static final StreamCodec<ByteBuf, ChangeCameraTypePacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ChangeCameraTypePacket::playerTarget, ByteBufCodecs.VAR_INT, ChangeCameraTypePacket::enumID,
            ChangeCameraTypePacket::new);

    @Override
    public Type<ChangeCameraTypePacket> type() {
        return TYPE;
    }
}
