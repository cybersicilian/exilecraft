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

/** Client asks the server to show a particle to everyone. */
public record UpdateParticlePacket(ParticleType<?> particle, double x, double y, double z, float xSpeed, float ySpeed, float zSpeed) implements CustomPacketPayload {
    public static final Type<UpdateParticlePacket> TYPE = new Type<>(Celestisynth.prefix("update_particle"));
    private static final StreamCodec<RegistryFriendlyByteBuf, ParticleType<?>> PARTICLE = ByteBufCodecs.registry(Registries.PARTICLE_TYPE);
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateParticlePacket> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        PARTICLE.encode(buf, p.particle);
        buf.writeDouble(p.x);
        buf.writeDouble(p.y);
        buf.writeDouble(p.z);
        buf.writeFloat(p.xSpeed);
        buf.writeFloat(p.ySpeed);
        buf.writeFloat(p.zSpeed);
    }, buf -> new UpdateParticlePacket(PARTICLE.decode(buf), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat(), buf.readFloat()));

    @Override
    public Type<UpdateParticlePacket> type() {
        return TYPE;
    }
}
