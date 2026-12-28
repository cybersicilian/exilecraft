package com.cybersicilian.exile.compat.plan;

import com.cybersicilian.exile.compat.ExileCompat;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.function.Consumer;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** A design can exceed both play-payload limits. Each connection assembles one ordered transfer at a time. */
public record DesignTransfer(Mode mode, GlobalPos site, ResourceLocation id, int offset, boolean last, byte[] bytes)
        implements CustomPacketPayload {
    public enum Mode { OPEN, SAVE, IMPORT }
    static final int PART = 24 * 1024;
    public static final Type<DesignTransfer> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, "design_part"));
    static final StreamCodec<FriendlyByteBuf, DesignTransfer> CODEC = StreamCodec.of((b, m) -> {
        b.writeEnum(m.mode);
        GlobalPos.STREAM_CODEC.encode(b, m.site);
        b.writeResourceLocation(m.id);
        b.writeVarInt(m.offset);
        b.writeBoolean(m.last);
        b.writeByteArray(m.bytes);
    }, b -> new DesignTransfer(b.readEnum(Mode.class), GlobalPos.STREAM_CODEC.decode(b), b.readResourceLocation(),
            b.readVarInt(), b.readBoolean(), b.readByteArray(PART)));

    @Override public Type<DesignTransfer> type() { return TYPE; }

    public static void upload(Mode mode, GlobalPos site, ResourceLocation original, Design design, Consumer<DesignTransfer> send) {
        send(mode, site, original, DesignData.encode(design), send);
    }

    static void send(Mode mode, GlobalPos site, ResourceLocation id, byte[] data, Consumer<DesignTransfer> send) {
        if (data.length > DesignData.MAX_BYTES) throw new IllegalArgumentException("oversize blueprint");
        for (int i = 0; i < data.length; i += PART) {
            int end = Math.min(i + PART, data.length);
            send.accept(new DesignTransfer(mode, site, id, i, end == data.length, Arrays.copyOfRange(data, i, end)));
        }
    }

    public static final class Inbox {
        private DesignTransfer first;
        private ByteArrayOutputStream data;
        private long deadline;

        public void clear() { first = null; data = null; }

        public Design accept(DesignTransfer part) {
            long now = net.minecraft.Util.getMillis();
            if (part.offset == 0) {
                first = part;
                deadline = now + 30000;
                data = new ByteArrayOutputStream();
            }
            if (first == null || now > deadline || part.mode != first.mode || !part.site.equals(first.site)
                    || !part.id.equals(first.id) || part.offset != data.size() || part.bytes.length == 0
                    || !part.last && part.bytes.length != PART || data.size() + part.bytes.length > DesignData.MAX_BYTES) {
                clear();
                return null;
            }
            data.writeBytes(part.bytes);
            if (!part.last) return null;
            byte[] payload = data.toByteArray();
            clear();
            return DesignData.decode(part.mode == Mode.OPEN ? part.id : Design.fresh(), payload);
        }
    }
}
