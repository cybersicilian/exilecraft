package com.cybersicilian.exile_core.ui.client.dusk;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.ToIntFunction;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/**
 * How fine an item is, for its card and its slot: 0 common, 1 uncommon, 2 rare, 3 epic, 4 legendary. The game's own
 * rarity, or a finer one a mod knows ({@link #add}); the highest wins. The rank is always shown as that many pips as
 * well as a colour.
 */
public final class ItemRank {
    private static final int[] COLOURS = {Dusk.LINE, Dusk.UNCOMMON, Dusk.RARE, Dusk.EPIC, Dusk.LEGENDARY};
    private static final List<ToIntFunction<ItemStack>> SOURCES = new CopyOnWriteArrayList<>();

    private ItemRank() {}

    /** Adds a mod's own rarity: the stack in, its rank out, 0 when it has nothing to say. */
    public static void add(ToIntFunction<ItemStack> source) { SOURCES.add(source); }

    public static int of(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        int rank = stack.getRarity().ordinal();
        for (ToIntFunction<ItemStack> s : SOURCES) rank = Math.max(rank, s.applyAsInt(stack));
        return Math.min(rank, COLOURS.length - 1);
    }

    public static int colour(int rank) { return COLOURS[rank]; }

    /** The glow behind an uncommon or better item in a 16-pixel slot, with a coloured line and the rank as pips on it. */
    public static void glow(GuiGraphics g, ItemStack stack, int x, int y) {
        int rank = of(stack);
        if (rank == 0) return;
        int c = colour(rank);
        g.fillGradient(x, y + 4, x + 16, y + 15, DuskArt.argb(c, 0), DuskArt.argb(c, 92));
        g.fill(x, y + 15, x + 16, y + 16, DuskArt.argb(c, 210));
        int px = x + 8 - rank * 3 / 2;
        for (int i = 0; i < rank; i++) g.fill(px + i * 3, y + 15, px + i * 3 + 2, y + 16, DuskArt.shade(c, 1.5f, 50));
    }
}
