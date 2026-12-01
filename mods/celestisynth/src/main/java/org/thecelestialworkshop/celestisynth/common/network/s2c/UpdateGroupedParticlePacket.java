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

/** Server tells clients to spawn a spread of particles. */
public record UpdateGroupedParticlePacket(ParticleType<?> particle, boolean overrideLimiter, double x, double y, double z,
                                          float xDist, float yDist, float zDist, float xSpeed, float ySpeed, float zSpeed, int count) implements CustomPacketPayload {
    public static final Type<UpdateGroupedParticlePacket> TYPE = new Type<>(Celestisynth.prefix("update_grouped_particle"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateGroupedParticlePacket> STREAM_CODEC = StreamCodec.of(
            UpdateGroupedParticlePacket::write, UpdateGroupedParticlePacket::read);
    private static final StreamCodec<RegistryFriendlyByteBuf, ParticleType<?>> PARTICLE = ByteBufCodecs.registry(Registries.PARTICLE_TYPE);

    private static void write(RegistryFriendlyByteBuf buf, UpdateGroupedParticlePacket p) {
        PARTICLE.encode(buf, p.particle);
        buf.writeBoolean(p.overrideLimiter);
        buf.writeDouble(p.x);
        buf.writeDouble(p.y);
        buf.writeDouble(p.z);
        buf.writeFloat(p.xDist);
        buf.writeFloat(p.yDist);
        buf.writeFloat(p.zDist);
        buf.writeFloat(p.xSpeed);
        buf.writeFloat(p.ySpeed);
        buf.writeFloat(p.zSpeed);
        buf.writeVarInt(p.count);
    }

    private static UpdateGroupedParticlePacket read(RegistryFriendlyByteBuf buf) {
        return new UpdateGroupedParticlePacket(PARTICLE.decode(buf), buf.readBoolean(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readVarInt());
    }

    @Override
    public Type<UpdateGroupedParticlePacket> type() {
        return TYPE;
    }
}
