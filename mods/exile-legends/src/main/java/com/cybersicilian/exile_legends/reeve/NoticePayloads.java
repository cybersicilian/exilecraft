package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile_legends.ExileLegends;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** The notice board's messages (#2146): what hangs on it, for its world board, and a pick from it. */
public final class NoticePayloads {
    private NoticePayloads() {}

    /** The most rows one board carries. */
    public static final int MOST = 60;

    /**
     * One row on the board: the ask's id (empty for a wanted notice, which can't be taken), the goods as a picture, how
     * many are still wanted (0: none to count), whether the reader carries some now, and its one line of words.
     */
    public record Row(String id, ItemStack icon, int remaining, boolean ready, Component line) {}

    /** Server to client: stand the board at {@code pos} up with these rows, or rewrite it after a pick. */
    public record View(BlockPos pos, List<Row> rows) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "notice_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeBlockPos(m.pos);
                    List<Row> rows = m.rows.subList(0, Math.min(MOST, m.rows.size()));
                    buf.writeVarInt(rows.size());
                    for (Row r : rows) {
                        buf.writeUtf(r.id());
                        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.icon());
                        buf.writeVarInt(r.remaining());
                        buf.writeBoolean(r.ready());
                        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, r.line());
                    }
                },
                buf -> {
                    BlockPos pos = buf.readBlockPos();
                    int n = Math.min(MOST, buf.readVarInt());
                    List<Row> rows = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        rows.add(new Row(buf.readUtf(), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), buf.readVarInt(),
                                buf.readBoolean(), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf)));
                    }
                    return new View(pos, rows);
                });

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: take ask {@code id} on at the board at {@code pos}, or ({@code deliver}) hand in what you carry for it. */
    public record Pick(BlockPos pos, String id, boolean deliver) implements CustomPacketPayload {
        public static final Type<Pick> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "notice_pick"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Pick> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeBlockPos(m.pos);
                    buf.writeUtf(m.id);
                    buf.writeBoolean(m.deliver);
                },
                buf -> new Pick(buf.readBlockPos(), buf.readUtf(), buf.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
