package com.cybersicilian.exile_core.holder;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;

/**
 * What a holder holds (docs/holders.md): things of one kind, sorted into lines. A line is every item that is the same
 * item with the same components (a seed's genome, a fish's length, a brew's strength, a letter's sender), so an item
 * taken out is exactly the item that went in. The kind is a key from {@link KindKeys} (an item id, a bee species, a
 * brew's potion), so one holder may hold several items of one kind (a species' princesses and drones). Immutable;
 * {@link Mutable} works on a copy.
 *
 * @param kind     the kind key every line shares; empty for an empty holder
 * @param lines    the lines, in the order they first came in
 * @param selected the line a use draws from (sneak-use in the air steps through them)
 * @param cap      how many things it holds, worked out from its {@link HolderType} when it last changed, so the
 *                 client's tooltip and fill bar need no registry
 */
public record HolderLines(String kind, List<Line> lines, int selected, int cap) {
    public static final HolderLines EMPTY = new HolderLines("", List.of(), 0, 0);

    /** {@code count} items, each exactly {@code item} (held at count 1); compared by item and components. */
    public record Line(ItemStack item, int count) {
        public static final Codec<Line> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemStack.SINGLE_ITEM_CODEC.fieldOf("item").forGetter(Line::item),
                ExtraCodecs.POSITIVE_INT.fieldOf("count").forGetter(Line::count)
        ).apply(i, Line::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Line> STREAM = StreamCodec.composite(
                ItemStack.STREAM_CODEC, Line::item, ByteBufCodecs.VAR_INT, Line::count, Line::new);

        public Line {
            item = item.copyWithCount(1);
        }

        public boolean matches(ItemStack stack) {
            return ItemStack.isSameItemSameComponents(item, stack);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Line l && count == l.count && matches(l.item);
        }

        @Override
        public int hashCode() {
            return 31 * ItemStack.hashItemAndComponents(item) + count;
        }
    }

    public static final Codec<HolderLines> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("kind", "").forGetter(HolderLines::kind),
            Line.CODEC.listOf().fieldOf("lines").forGetter(HolderLines::lines),
            Codec.INT.optionalFieldOf("selected", 0).forGetter(HolderLines::selected),
            Codec.INT.optionalFieldOf("cap", 0).forGetter(HolderLines::cap)
    ).apply(i, HolderLines::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, HolderLines> STREAM = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, HolderLines::kind,
            Line.STREAM.apply(ByteBufCodecs.list()), HolderLines::lines,
            ByteBufCodecs.VAR_INT, HolderLines::selected,
            ByteBufCodecs.VAR_INT, HolderLines::cap, HolderLines::new);

    public HolderLines {
        lines = List.copyOf(lines);
        if (lines.isEmpty()) kind = "";
        selected = lines.isEmpty() ? 0 : Math.floorMod(selected, lines.size());
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    public int total() {
        int n = 0;
        for (Line l : lines) n += l.count();
        return n;
    }

    /** How many things fit. */
    public int capacity() {
        return cap;
    }

    /** One item of the selected line (count 1), or empty: what a use draws and what the loupe reads. */
    public ItemStack selectedItem() {
        return lines.isEmpty() ? ItemStack.EMPTY : lines.get(selected).item().copy();
    }

    /** A changeable copy, holding as much as {@code capFor} says for a stack of its kind ({@link HolderType#capacityFor}). */
    public static final class Mutable {
        private final List<Line> lines;
        private String kind;
        private int selected;
        private final java.util.function.ToIntFunction<ItemStack> capFor;

        public Mutable(HolderLines from, java.util.function.ToIntFunction<ItemStack> capFor) {
            lines = new ArrayList<>(from.lines());
            kind = from.kind();
            selected = from.selected();
            this.capFor = capFor;
        }

        public Mutable(HolderLines from, HolderType type) {
            this(from, type::capacityFor);
        }

        int cap() {
            return lines.isEmpty() ? 0 : capFor.applyAsInt(lines.getFirst().item());
        }

        public boolean isEmpty() {
            return lines.isEmpty();
        }

        int total() {
            int n = 0;
            for (Line l : lines) n += l.count();
            return n;
        }

        /** Room for {@code stack} of kind {@code stackKind}: none for another kind, else what the capacity leaves. */
        public int room(ItemStack stack, String stackKind) {
            if (stack.isEmpty() || stackKind.isEmpty() || (!lines.isEmpty() && !kind.equals(stackKind))) return 0;
            int cap = lines.isEmpty() ? capFor.applyAsInt(stack) : cap();
            return Math.max(0, cap - total());
        }

        /**
         * Takes up to {@code max} of {@code stack} onto its line (a new line if none matches) and shrinks the stack by
         * as many. Returns how many went in: none for another kind or a full holder.
         */
        public int insert(ItemStack stack, String stackKind, int max) {
            int n = Math.min(Math.min(stack.getCount(), max), room(stack, stackKind));
            if (n <= 0) return 0;
            kind = stackKind;
            for (int i = 0; i < lines.size(); i++) {
                Line l = lines.get(i);
                if (l.matches(stack)) {
                    lines.set(i, new Line(l.item(), l.count() + n));
                    stack.shrink(n);
                    return n;
                }
            }
            lines.add(new Line(stack, n));
            stack.shrink(n);
            return n;
        }

        /** Up to {@code max} items of the selected line, with all their components; the line goes when it runs out. */
        public ItemStack takeSelected(int max) {
            return take(selected, max);
        }

        /** Up to {@code max} items of line {@code index}; the line goes when it runs out, the selection stays on its line. */
        public ItemStack take(int index, int max) {
            if (index < 0 || index >= lines.size() || max <= 0) return ItemStack.EMPTY;
            Line l = lines.get(index);
            int n = Math.min(max, l.count());
            ItemStack out = l.item().copyWithCount(n);
            if (n == l.count()) {
                lines.remove(index);
                if (index < selected) selected--;
                if (selected >= lines.size()) selected = 0;
            } else {
                lines.set(index, new Line(l.item(), l.count() - n));
            }
            return out;
        }

        public void cycle(int by) {
            if (!lines.isEmpty()) selected = Math.floorMod(selected + by, lines.size());
        }

        public HolderLines toImmutable() {
            return new HolderLines(kind, lines, selected, cap());
        }
    }
}
