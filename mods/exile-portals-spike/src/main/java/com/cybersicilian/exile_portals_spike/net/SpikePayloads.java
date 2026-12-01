package com.cybersicilian.exile_portals_spike.net;

import com.cybersicilian.exile_portals_spike.ExilePortalsSpike;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The spike's four messages, server to client. Sections are vanilla's chunk-packet encoding plus two light layers. */
public final class SpikePayloads {
    private SpikePayloads() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payloadType(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ExilePortalsSpike.MODID, path));
    }

    static Vec3 readVec(FriendlyByteBuf b) { return new Vec3(b.readDouble(), b.readDouble(), b.readDouble()); }

    static void writeVec(FriendlyByteBuf b, Vec3 v) { b.writeDouble(v.x); b.writeDouble(v.y); b.writeDouble(v.z); }

    /**
     * A window opens: a {@code width x depth} floor hole whose plane is at {@code nearCenter}, showing {@code farDim}
     * round {@code farCenter}. The box is sections {@code [minSx, minSx+sx) x [minSy, ...) x [minSz, ...)}.
     */
    public record Open(int id, ResourceKey<Level> farDim, Vec3 nearCenter, Vec3 farCenter, int width, int depth,
                       int minSx, int minSy, int minSz, int sx, int sy, int sz, boolean skyLight, float ambient) implements CustomPacketPayload {
        public static final Type<Open> TYPE = SpikePayloads.payloadType("open");
        public static final StreamCodec<FriendlyByteBuf, Open> CODEC = CustomPacketPayload.codec(Open::write, Open::new);

        Open(FriendlyByteBuf b) {
            this(b.readVarInt(), b.readResourceKey(Registries.DIMENSION), readVec(b), readVec(b), b.readVarInt(), b.readVarInt(),
                    b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readFloat());
        }

        void write(FriendlyByteBuf b) {
            b.writeVarInt(id); b.writeResourceKey(farDim); writeVec(b, nearCenter); writeVec(b, farCenter);
            b.writeVarInt(width); b.writeVarInt(depth); b.writeVarInt(minSx); b.writeVarInt(minSy); b.writeVarInt(minSz);
            b.writeVarInt(sx); b.writeVarInt(sy); b.writeVarInt(sz); b.writeBoolean(skyLight); b.writeFloat(ambient);
        }

        public int sectionCount() { return sx * sy * sz; }

        @Override public Type<Open> type() { return TYPE; }
    }

    /** One section of the far box: {@code LevelChunkSection.write} bytes, then sky and block light (empty = none). */
    public record Section(int id, int x, int y, int z, byte[] states, byte[] sky, byte[] block) implements CustomPacketPayload {
        public static final Type<Section> TYPE = SpikePayloads.payloadType("section");
        public static final StreamCodec<FriendlyByteBuf, Section> CODEC = CustomPacketPayload.codec(Section::write, Section::new);

        Section(FriendlyByteBuf b) {
            this(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readByteArray(), b.readByteArray(), b.readByteArray());
        }

        void write(FriendlyByteBuf b) {
            b.writeVarInt(id); b.writeVarInt(x); b.writeVarInt(y); b.writeVarInt(z);
            b.writeByteArray(states); b.writeByteArray(sky); b.writeByteArray(block);
        }

        @Override public Type<Section> type() { return TYPE; }
    }

    /** Block changes inside the far box since the last tick: packed positions and global block-state ids. */
    public record Delta(int id, long[] positions, int[] states) implements CustomPacketPayload {
        public static final Type<Delta> TYPE = SpikePayloads.payloadType("delta");
        public static final StreamCodec<FriendlyByteBuf, Delta> CODEC = CustomPacketPayload.codec(Delta::write, Delta::new);

        Delta(FriendlyByteBuf b) { this(b.readVarInt(), b.readLongArray(), b.readVarIntArray()); }

        void write(FriendlyByteBuf b) { b.writeVarInt(id); b.writeLongArray(positions); b.writeVarIntArray(states); }

        @Override public Type<Delta> type() { return TYPE; }
    }

    /** Sent just before the server moves this player through window {@code id}: keep drawing its box on the far side. */
    public record Cross(int id) implements CustomPacketPayload {
        public static final Type<Cross> TYPE = SpikePayloads.payloadType("cross");
        public static final StreamCodec<FriendlyByteBuf, Cross> CODEC = CustomPacketPayload.codec(Cross::write, Cross::new);

        Cross(FriendlyByteBuf b) { this(b.readVarInt()); }

        void write(FriendlyByteBuf b) { b.writeVarInt(id); }

        @Override public Type<Cross> type() { return TYPE; }
    }
}
