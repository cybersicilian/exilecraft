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

/** Server syncs an entity's Celestisynth state (frostbound, true invisibility, phantom tag, quasar imbue) to clients. */
public record EntityStatePacket(int entityId, net.minecraft.nbt.CompoundTag data) implements CustomPacketPayload {
    public static final Type<EntityStatePacket> TYPE = new Type<>(Celestisynth.prefix("entity_state"));
    public static final StreamCodec<ByteBuf, EntityStatePacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, EntityStatePacket::entityId, ByteBufCodecs.COMPOUND_TAG, EntityStatePacket::data, EntityStatePacket::new);

    @Override
    public Type<EntityStatePacket> type() {
        return TYPE;
    }
}
