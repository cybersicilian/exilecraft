package com.cybersicilian.exile_core.ui.board;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * A world board seen by everyone near it ({@link BoardRelay}): its owner's client says what it shows and where its
 * owner is on it, and the server passes that on to the players around. The board is drawn the same for them, the card
 * pointed at lifted, the search on its plate and the slip beside it; only its owner can use it.
 */
public final class BoardPayloads {
    private BoardPayloads() {}

    public static final int MOST_ENTRIES = 160, MOST_TYPED = 32, MOST_FIGURE = 12;

    /** One thing on a board: its picture, whether it can be had now, and the figure by it. */
    public record Entry(ItemStack item, boolean lit, String figure) {}

    /**
     * What a board shows: the block it stands on, the way it faces (from its reader's side to the far one), what it is
     * made of ({@code WorldBoard.Look} by order), how far past the block's middle it stands, whether on legs, and what
     * hangs on it.
     */
    public record Face(BlockPos pos, Direction facing, int look, float behind, boolean legs, List<Entry> entries) {}

    /**
     * Where its owner is on a board: rows scrolled past, the thing pointed at (-1: none), the search written on its
     * plate, whether the pen is on it, the things the search keeps (null: all), and the slip of the thing pointed at.
     */
    public record State(int scroll, int entry, String typed, boolean writing, @Nullable List<Integer> kept,
                        @Nullable BoardSide side) {
        public static final State NONE = new State(0, -1, "", false, null, null);

        /** Whether it fits a board of {@code size} things. */
        public boolean fits(int size) {
            return scroll >= 0 && entry >= -1 && entry < size && (kept == null || kept.stream().allMatch(i -> i >= 0 && i < size));
        }
    }

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    private static void writeFace(RegistryFriendlyByteBuf buf, Face f) {
        buf.writeBlockPos(f.pos);
        buf.writeEnum(f.facing);
        buf.writeVarInt(f.look);
        buf.writeFloat(f.behind);
        buf.writeBoolean(f.legs);
        BoardSide.writeList(buf, f.entries, (b, e) -> {
            ItemStack.OPTIONAL_STREAM_CODEC.encode(b, e.item());
            b.writeBoolean(e.lit());
            b.writeUtf(e.figure(), MOST_FIGURE);
        });
    }

    private static Face readFace(RegistryFriendlyByteBuf buf) {
        return new Face(buf.readBlockPos(), buf.readEnum(Direction.class), buf.readVarInt(), buf.readFloat(), buf.readBoolean(),
                BoardSide.readList(buf, MOST_ENTRIES,
                        b -> new Entry(ItemStack.OPTIONAL_STREAM_CODEC.decode(b), b.readBoolean(), b.readUtf(MOST_FIGURE))));
    }

    private static void writeState(RegistryFriendlyByteBuf buf, State s) {
        buf.writeVarInt(s.scroll);
        buf.writeVarInt(s.entry + 1);
        buf.writeUtf(s.typed, MOST_TYPED);
        buf.writeBoolean(s.writing);
        buf.writeBoolean(s.kept != null);
        if (s.kept != null) BoardSide.writeList(buf, s.kept, (b, i) -> b.writeVarInt(i));
        BoardSide.writeMaybe(buf, s.side);
    }

    private static State readState(RegistryFriendlyByteBuf buf) {
        int scroll = buf.readVarInt(), entry = buf.readVarInt() - 1;
        String typed = buf.readUtf(MOST_TYPED);
        boolean writing = buf.readBoolean();
        List<Integer> kept = buf.readBoolean() ? BoardSide.readList(buf, MOST_ENTRIES, RegistryFriendlyByteBuf::readVarInt) : null;
        return new State(scroll, entry, typed, writing, kept, BoardSide.readMaybe(buf));
    }

    // ---- From the owner's client ------------------------------------------------------------------------------------

    /** A board stood up, or what hangs on it changed. */
    public record Stand(Face face) implements CustomPacketPayload {
        public static final Type<Stand> TYPE = new Type<>(id("board_stand"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Stand> CODEC =
                StreamCodec.of((buf, m) -> writeFace(buf, m.face), buf -> new Stand(readFace(buf)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Its owner moved on it. */
    public record Point(State state) implements CustomPacketPayload {
        public static final Type<Point> TYPE = new Type<>(id("board_point"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Point> CODEC =
                StreamCodec.of((buf, m) -> writeState(buf, m.state), buf -> new Point(readState(buf)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** It folded away. */
    public record Fold() implements CustomPacketPayload {
        public static final Type<Fold> TYPE = new Type<>(id("board_fold"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Fold> CODEC = StreamCodec.unit(new Fold());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    // ---- To the players around ----------------------------------------------------------------------------------

    /** Someone's board, whole: when it stands, when what hangs on it changes, and when you come near it. */
    public record Seen(int owner, Face face, State state) implements CustomPacketPayload {
        public static final Type<Seen> TYPE = new Type<>(id("board_seen"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Seen> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeVarInt(m.owner);
                    writeFace(buf, m.face);
                    writeState(buf, m.state);
                },
                buf -> new Seen(buf.readVarInt(), readFace(buf), readState(buf)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Where its owner is on it now. */
    public record Moved(int owner, State state) implements CustomPacketPayload {
        public static final Type<Moved> TYPE = new Type<>(id("board_moved"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Moved> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeVarInt(m.owner);
                    writeState(buf, m.state);
                },
                buf -> new Moved(buf.readVarInt(), readState(buf)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** It folded away. */
    public record Gone(int owner) implements CustomPacketPayload {
        public static final Type<Gone> TYPE = new Type<>(id("board_gone"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Gone> CODEC =
                StreamCodec.of((buf, m) -> buf.writeVarInt(m.owner), buf -> new Gone(buf.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
