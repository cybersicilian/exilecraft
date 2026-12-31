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

/**
 * The town boards' messages (#2146): the sheets pinned on the notice board and a pick from it, and the census board's
 * cards (folk/CensusBoard, all of them read only) for its world board.
 */
public final class NoticePayloads {
    private NoticePayloads() {}

    /** Both notice views use the same explicit handover. Sneak-use inspects an order or a physical shipment. */
    public static boolean transfer(String id, boolean ready, boolean secondary, boolean otherwise) {
        if (com.cybersicilian.exile_commons.law.fence.FenceJob.ID.equals(id)) return !secondary;
        if (com.cybersicilian.exile_commons.world.TownWaste.HAUL.equals(id)) return !secondary;
        if (id.startsWith(com.cybersicilian.exile_commons.world.BuildAsks.PREFIX)) return ready && !secondary;
        if (com.cybersicilian.exile_commons.world.ErrandBoard.shipment(id)) return !secondary;
        return otherwise;
    }

    /** The most rows one board carries. */
    public static final int MOST = 60;

    /**
     * One row on the board: the ask's id (empty for a card that is read, not taken: a wanted notice, a census card), its
     * picture (the goods, a person's face), how many are still wanted (0: none to count), whether it is lit (the reader
     * carries some now; on the census, the living), and its one line of words.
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

    /** Server to client: what is pinned on the notice board whose foot is at {@code pos}, as this player reads it. */
    public record Pinned(BlockPos pos, List<Poster> posters) implements CustomPacketPayload {
        public static final Type<Pinned> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "notice_pinned"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Pinned> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeBlockPos(m.pos);
                    List<Poster> some = m.posters.subList(0, Math.min(MOST, m.posters.size()));
                    buf.writeVarInt(some.size());
                    for (Poster p : some) Poster.CODEC.encode(buf, p);
                },
                buf -> {
                    BlockPos pos = buf.readBlockPos();
                    int n = Math.min(MOST, buf.readVarInt());
                    List<Poster> posters = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) posters.add(Poster.CODEC.decode(buf));
                    return new Pinned(pos, posters);
                });

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: use the sheet {@code id} on the board at {@code pos} (empty: the board itself, with goods in hand); {@code deliver} to hand in what you carry for it. */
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
