package com.cybersicilian.exile_core.vanity;

import com.cybersicilian.exile_core.vanity.VanityContainer.VanitySlot;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.cybersicilian.exile_core.vanity.dye.DyeSlot;
import net.minecraft.world.inventory.Slot;

/**
 * Where an inventory view puts the vanity places and their row dyes, in menu pixels (a slot's top-left item pixel):
 * the four body places down a column from {@code top}, their dyes down another, the places beside the armour (face,
 * neck, waist, hands) and their dyes in a second pair of columns ({@code sideX}, {@code sideDyeX}), and the cape's pair on
 * a row of its own. One per view, so each view's numbers are written once: vanilla's screen ({@link #VANILLA}), and a
 * strip right of the panel ({@link #strip}) for Exile's inventory and a worn backpack's.
 */
public record VanityLayout(int placeX, int dyeX, int top, int capeX, int capeDyeX, int capeY, int sideX, int sideDyeX) {
    private static final int SLOT = 18;
    /** A {@code sideX} for a view with no room for the second pair of columns: those slots are inactive there. */
    public static final int NO_SIDE = Integer.MIN_VALUE;
    /**
     * Vanilla's inventory screen: the dye column between the narrowed preview and the vanity column, the cape's pair below
     * the crafting grid, left of the offhand moved there ({@link Vanity#OFFHAND_X}). It has no room for the places beside
     * the armour: Exile's inventory, which survival opens, shows them.
     */
    public static final VanityLayout VANILLA = new VanityLayout(77, 59, 8, 134, 116, Vanity.BOTTOM_Y, NO_SIDE, NO_SIDE);
    /** For a menu whose screen places the slots itself (a worn backpack's, whose layout moves with its storage). */
    public static final VanityLayout UNPLACED = new VanityLayout(0, 0, 0, 0, 0, 0, 0, 0);
    /**
     * The strip right of a panel: its places this far past the panel's edge, the gap between its two pairs of columns
     * (each place has an eye left of it that hides its row, in the inset or the gap), and its width past that edge.
     */
    public static final int STRIP_INSET = 5, STRIP_GAP = 6, STRIP_WIDTH = STRIP_INSET + 4 * SLOT + STRIP_GAP + 6;

    /**
     * A strip right of a panel whose right edge is at {@code right}: places, then dyes, head to feet from {@code top},
     * the places beside the armour in the next two columns, the cape's pair last.
     */
    public static VanityLayout strip(int right, int top) {
        int x = right + STRIP_INSET, side = x + 2 * SLOT + STRIP_GAP;
        return new VanityLayout(x, x + SLOT, top, x, x + SLOT, top + 4 * SLOT, side, side + SLOT);
    }

    /** Whether this view shows place {@code p}. */
    public boolean has(Place p) { return !p.beside() || sideX != NO_SIDE; }

    public int x(Place p, boolean dye) {
        if (p == Place.CAPE) return dye ? capeDyeX : capeX;
        if (p.beside()) return has(p) ? dye ? sideDyeX : sideX : -10000;
        return dye ? dyeX : placeX;
    }

    public int y(Place p) {
        return p == Place.CAPE ? capeY : top + p.row * SLOT;
    }

    /** Where a vanity or dye slot goes (for a screen that places them). */
    public int x(Slot slot) {
        return slot instanceof DyeSlot d ? x(d.row(), true) : x(((VanitySlot) slot).place(), false);
    }

    public int y(Slot slot) {
        return y(slot instanceof DyeSlot d ? d.row() : ((VanitySlot) slot).place());
    }
}
