package com.cybersicilian.exile_portals.net;

import com.cybersicilian.exile_portals.ExilePortals;
import com.cybersicilian.exile_portals.far.BoxPlan;
import com.cybersicilian.exile_portals.window.Window;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The messages, all server to client. A window opens with its far box's plan, the box's sections follow once, then
 * block changes as deltas and the light they change, section by section; a window closes; and a crossing is announced
 * just before the server moves the player.
 */
public final class Payloads {
    private Payloads() {
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> typeOf(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ExilePortals.MODID, path));
    }

    /** A window opens for this player: its box is {@code plan}; the far level has sky light and this ambient light. */
    public record Open(Window window, BoxPlan plan, boolean sky, float ambient) implements CustomPacketPayload {
        public static final Type<Open> TYPE = typeOf("open");
        public static final StreamCodec<io.netty.buffer.ByteBuf, Open> CODEC = StreamCodec.composite(
                Window.STREAM, Open::window, BoxPlan.STREAM, Open::plan, ByteBufCodecs.BOOL, Open::sky,
                ByteBufCodecs.FLOAT, Open::ambient, Open::new);

        @Override
        public Type<Open> type() {
            return TYPE;
        }
    }

    /** One section of the far box: {@code LevelChunkSection.write} bytes, then sky and block light (empty: none). */
    public record Section(UUID id, int x, int y, int z, byte[] states, byte[] sky, byte[] block)
            implements CustomPacketPayload {
        public static final Type<Section> TYPE = typeOf("section");
        /** Seven fields are past vanilla's composite codec: written by hand. */
        public static final StreamCodec<FriendlyByteBuf, Section> CODEC = CustomPacketPayload.codec(Section::write, Section::new);

        Section(FriendlyByteBuf b) {
            this(b.readUUID(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readByteArray(), b.readByteArray(),
                    b.readByteArray());
        }

        void write(FriendlyByteBuf b) {
            b.writeUUID(id);
            b.writeVarInt(x);
            b.writeVarInt(y);
            b.writeVarInt(z);
            b.writeByteArray(states);
            b.writeByteArray(sky);
            b.writeByteArray(block);
        }

        @Override
        public Type<Section> type() {
            return TYPE;
        }
    }

    /** Block changes in the far box since the last tick: packed positions and global block-state ids. */
    public record Delta(UUID id, List<Long> positions, List<Integer> states) implements CustomPacketPayload {
        public static final Type<Delta> TYPE = typeOf("delta");
        public static final StreamCodec<io.netty.buffer.ByteBuf, Delta> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Delta::id, ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list()), Delta::positions,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), Delta::states, Delta::new);

        @Override
        public Type<Delta> type() {
            return TYPE;
        }
    }

    /**
     * The light of one section of the far box, sent again after a block change near it has settled: sky and block
     * light as in {@link Section} (empty: none).
     */
    public record Light(UUID id, int x, int y, int z, byte[] sky, byte[] block) implements CustomPacketPayload {
        public static final Type<Light> TYPE = typeOf("light");
        public static final StreamCodec<FriendlyByteBuf, Light> CODEC = CustomPacketPayload.codec(Light::write, Light::new);

        Light(FriendlyByteBuf b) {
            this(b.readUUID(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readByteArray(), b.readByteArray());
        }

        void write(FriendlyByteBuf b) {
            b.writeUUID(id);
            b.writeVarInt(x);
            b.writeVarInt(y);
            b.writeVarInt(z);
            b.writeByteArray(sky);
            b.writeByteArray(block);
        }

        @Override
        public Type<Light> type() {
            return TYPE;
        }
    }

    /** The window is gone, or out of range: drop its box. */
    public record Close(UUID id) implements CustomPacketPayload {
        public static final Type<Close> TYPE = typeOf("close");
        public static final StreamCodec<io.netty.buffer.ByteBuf, Close> CODEC =
                StreamCodec.composite(UUIDUtil.STREAM_CODEC, Close::id, Close::new);

        @Override
        public Type<Close> type() {
            return TYPE;
        }
    }

    /** Sent just before the server moves this player through window {@code id}: skip the loading screen. */
    public record Cross(UUID id) implements CustomPacketPayload {
        public static final Type<Cross> TYPE = typeOf("cross");
        public static final StreamCodec<io.netty.buffer.ByteBuf, Cross> CODEC =
                StreamCodec.composite(UUIDUtil.STREAM_CODEC, Cross::id, Cross::new);

        @Override
        public Type<Cross> type() {
            return TYPE;
        }
    }
}
