package com.cybersicilian.exile_core.ui.board;

import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The recipe slip held up beside a world board while one of its things is pointed at: what goes in, laid out as it is
 * made (a shaped recipe in its own shape, any other in rows of three), and what comes out. A cell whose ingredient is
 * not in reach is in shade; a cell that takes many kinds shows each in turn, only the ones in reach when there are any.
 * Built on the server, where the recipe and what is in reach are both known, and sent with each card, so a slip needs
 * no recipe lookup on the client and works for every kind of recipe a board shows.
 *
 * @param cols    the grid's width
 * @param cells   in reading order; a gap in a shape is {@link Cell#GAP}
 * @param results what it makes, then what else comes out
 */
public record BoardSide(int cols, List<Cell> cells, List<ItemStack> results) {
    public static final int MOST_CELLS = 49, MOST_OPTIONS = 8, MOST_RESULTS = 3;

    /** One cell: the kinds it takes, each with the count it wants, and whether it can be had in reach. */
    public record Cell(List<ItemStack> options, boolean lit) {
        public static final Cell GAP = new Cell(List.of(), true);

        public boolean gap() { return options.isEmpty(); }

        /** The kind shown at {@code millis}: each in turn, a second apiece. */
        public ItemStack shown(long millis) {
            return options.isEmpty() ? ItemStack.EMPTY : options.get((int) (millis / 1000 % options.size()));
        }
    }

    public BoardSide {
        cols = Math.max(1, cols);
        cells = List.copyOf(cells.subList(0, Math.min(cells.size(), MOST_CELLS)));
        results = List.copyOf(results.subList(0, Math.min(results.size(), MOST_RESULTS)));
    }

    /** Cells with no shape of their own, in rows of three. */
    public static BoardSide listed(List<Cell> cells, List<ItemStack> results) {
        return new BoardSide(Math.min(3, Math.max(1, cells.size())), cells, results);
    }

    public int rows() { return (cells.size() + cols - 1) / cols; }

    /** An ingredient's cell from the kinds it takes: those {@code inReach} alone when there are any, {@code count} each. */
    public static Cell cell(ItemStack[] kinds, int count, Predicate<Item> inReach, boolean lit) {
        List<ItemStack> near = new ArrayList<>(), all = new ArrayList<>();
        for (ItemStack k : kinds) {
            if (k.isEmpty()) continue;
            ItemStack one = k.copyWithCount(Math.max(1, count));
            all.add(one);
            if (inReach.test(k.getItem())) near.add(one);
        }
        List<ItemStack> shown = near.isEmpty() ? all : near;
        return new Cell(shown.subList(0, Math.min(shown.size(), MOST_OPTIONS)), lit);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, BoardSide> CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeVarInt(s.cols);
                writeList(buf, s.cells, (b, c) -> {
                    b.writeBoolean(c.lit());
                    writeList(b, c.options(), BoardSide::writeStack);
                });
                writeList(buf, s.results, BoardSide::writeStack);
            },
            buf -> new BoardSide(buf.readVarInt(),
                    readList(buf, MOST_CELLS, b -> {
                        boolean lit = b.readBoolean();
                        return new Cell(readList(b, MOST_OPTIONS, BoardSide::readStack), lit);
                    }),
                    readList(buf, MOST_RESULTS, BoardSide::readStack)));

    /** A slip or none. */
    public static void writeMaybe(RegistryFriendlyByteBuf buf, @Nullable BoardSide side) {
        buf.writeBoolean(side != null);
        if (side != null) CODEC.encode(buf, side);
    }

    @Nullable
    public static BoardSide readMaybe(RegistryFriendlyByteBuf buf) { return buf.readBoolean() ? CODEC.decode(buf) : null; }

    // ---- Lists that a reader caps, so a bad message can't ask for a huge one ----------------------------------------

    public interface Writer<T> { void write(RegistryFriendlyByteBuf buf, T t); }

    public static <T> void writeList(RegistryFriendlyByteBuf buf, List<T> list, Writer<T> each) {
        buf.writeVarInt(list.size());
        for (T t : list) each.write(buf, t);
    }

    public static <T> List<T> readList(RegistryFriendlyByteBuf buf, int most, Function<RegistryFriendlyByteBuf, T> each) {
        int n = buf.readVarInt();
        if (n < 0 || n > most) throw new DecoderException("a list of " + n + ", most " + most);
        List<T> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(each.apply(buf));
        return out;
    }

    private static void writeStack(RegistryFriendlyByteBuf buf, ItemStack s) { ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, s); }

    private static ItemStack readStack(RegistryFriendlyByteBuf buf) { return ItemStack.OPTIONAL_STREAM_CODEC.decode(buf); }
}
