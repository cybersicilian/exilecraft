package com.cybersicilian.exile_genomics.packet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What a seed packet holds: one kind of seed or sapling, sorted into lines. A line is every seed that is the same item
 * with the same components (its genome, a line name given at the anvil, anything another mod put on it), so a seed
 * taken out is exactly the seed that went in. Immutable; {@link Mutable} works on a copy.
 *
 * @param lines    the lines, in the order they first came in
 * @param selected the line planting draws from (sneak-use in the air steps through them)
 */
public record SeedPacketContents(List<Line> lines, int selected) {
    /** A packet holds as many seeds as this many full stacks of its kind (1,024 seeds at the pack's x4 stacks). */
    public static final int CAPACITY_STACKS = 4;
    public static final SeedPacketContents EMPTY = new SeedPacketContents(List.of(), 0);

    /**
     * {@code count} seeds, each exactly {@code seed} (held at count 1). ItemStack has no value equality, so the line
     * compares by item and components, as the data component system needs.
     */
    public record Line(ItemStack seed, int count) {
        public static final Codec<Line> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemStack.SINGLE_ITEM_CODEC.fieldOf("seed").forGetter(Line::seed),
                ExtraCodecs.POSITIVE_INT.fieldOf("count").forGetter(Line::count)
        ).apply(i, Line::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Line> STREAM = StreamCodec.composite(
                ItemStack.STREAM_CODEC, Line::seed, ByteBufCodecs.VAR_INT, Line::count, Line::new);

        public Line {
            seed = seed.copyWithCount(1);
        }

        /** Whether {@code stack} belongs on this line: same item, same components. */
        public boolean matches(ItemStack stack) {
            return ItemStack.isSameItemSameComponents(seed, stack);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Line l && count == l.count && matches(l.seed);
        }

        @Override
        public int hashCode() {
            return 31 * ItemStack.hashItemAndComponents(seed) + count;
        }
    }

    public static final Codec<SeedPacketContents> CODEC = RecordCodecBuilder.create(i -> i.group(
            Line.CODEC.listOf().fieldOf("lines").forGetter(SeedPacketContents::lines),
            Codec.INT.optionalFieldOf("selected", 0).forGetter(SeedPacketContents::selected)
    ).apply(i, SeedPacketContents::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, SeedPacketContents> STREAM = StreamCodec.composite(
            Line.STREAM.apply(ByteBufCodecs.list()), SeedPacketContents::lines,
            ByteBufCodecs.VAR_INT, SeedPacketContents::selected, SeedPacketContents::new);

    public SeedPacketContents {
        lines = List.copyOf(lines);
        selected = lines.isEmpty() ? 0 : Math.floorMod(selected, lines.size());
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    /** The kind of seed the packet holds, or empty for an empty packet. */
    public Optional<Item> kind() {
        return lines.isEmpty() ? Optional.empty() : Optional.of(lines.getFirst().seed().getItem());
    }

    public int total() {
        int n = 0;
        for (Line l : lines) n += l.count();
        return n;
    }

    public int capacity() {
        return lines.isEmpty() ? 0 : CAPACITY_STACKS * lines.getFirst().seed().getMaxStackSize();
    }

    public Optional<Line> selectedLine() {
        return lines.isEmpty() ? Optional.empty() : Optional.of(lines.get(selected));
    }

    /** One seed of the selected line (count 1), or empty: what the packet plants next and what the loupe reads. */
    public ItemStack selectedSeed() {
        return selectedLine().map(l -> l.seed().copy()).orElse(ItemStack.EMPTY);
    }

    /** A changeable copy of these contents. */
    public static final class Mutable {
        private final List<Line> lines;
        private int selected;

        public Mutable(SeedPacketContents contents) {
            lines = new ArrayList<>(contents.lines());
            selected = contents.selected();
        }

        public boolean isEmpty() {
            return lines.isEmpty();
        }

        public int room(ItemStack stack) {
            SeedPacketContents now = toImmutable();
            if (stack.isEmpty() || now.kind().map(k -> !stack.is(k)).orElse(false)) return 0;
            int cap = now.isEmpty() ? CAPACITY_STACKS * stack.getMaxStackSize() : now.capacity();
            return Math.max(0, cap - now.total());
        }

        /**
         * Takes up to {@code max} of {@code stack} onto its line (a new line if none matches) and shrinks the stack by
         * as many. Returns how many went in: none when the stack is another kind or the packet is full.
         */
        public int insert(ItemStack stack, int max) {
            int n = Math.min(Math.min(stack.getCount(), max), room(stack));
            if (n <= 0) return 0;
            for (int i = 0; i < lines.size(); i++) {
                Line l = lines.get(i);
                if (l.matches(stack)) {
                    lines.set(i, new Line(l.seed(), l.count() + n));
                    stack.shrink(n);
                    return n;
                }
            }
            lines.add(new Line(stack, n));
            stack.shrink(n);
            return n;
        }

        public int insert(ItemStack stack) {
            return insert(stack, Integer.MAX_VALUE);
        }

        /** Up to {@code max} seeds of the selected line, with all their components; the line goes when it runs out. */
        public ItemStack takeSelected(int max) {
            if (lines.isEmpty() || max <= 0) return ItemStack.EMPTY;
            Line l = lines.get(selected);
            int n = Math.min(max, l.count());
            ItemStack out = l.seed().copyWithCount(n);
            if (n == l.count()) {
                lines.remove(selected);
                if (selected >= lines.size()) selected = 0;
            } else {
                lines.set(selected, new Line(l.seed(), l.count() - n));
            }
            return out;
        }

        /** Steps the selected line by {@code by} (wrapping). */
        public void cycle(int by) {
            if (!lines.isEmpty()) selected = Math.floorMod(selected + by, lines.size());
        }

        public SeedPacketContents toImmutable() {
            return new SeedPacketContents(lines, selected);
        }
    }
}
