package com.cybersicilian.exile_core.inventory;

import static com.cybersicilian.exile_core.inventory.InventoryLayout.*;

/**
 * The inventory with only its open rows: {@code pack} of the worn pack's four and {@code own} of your own three. The
 * rows between the body and the hotbar close up over the ones that are not open, so the panel is as tall as what you
 * can carry and grows with pockets and packs. Pack rows open from the bottom up, your own from the hotbar up.
 *
 * <p>Positions are the panel's pixels, as {@link InventoryLayout}'s, which is this with everything open ({@link #FULL}).
 */
public record InventoryRows(int pack, int own) {
    public static final InventoryRows FULL = new InventoryRows(PACK_ROWS, OWN_ROWS);

    public InventoryRows {
        pack = Math.max(0, Math.min(PACK_ROWS, pack));
        own = Math.max(0, Math.min(OWN_ROWS, own));
    }

    /** The rows {@code packSlots} slots of a worn pack take (a part-filled row counts), and {@code own} rows of yours. */
    public static InventoryRows of(int packSlots, int own) {
        return new InventoryRows((packSlots + 8) / 9, own);
    }

    private int packCut() { return (PACK_ROWS - pack) * SLOT; }

    /** Pixels the closed rows take off the full panel. */
    public int cut() { return packCut() + (OWN_ROWS - own) * SLOT; }

    public int height() { return HEIGHT - cut(); }

    /** The head line over your own rows. */
    public int headY() { return HEAD_Y - packCut(); }

    public int hotbarY() { return HOTBAR_Y - cut(); }

    /** The y of pack slot {@code i} (0 is the bottom row's left slot). */
    public int packY(int i) { return PACK_Y + (pack - 1 - i / 9) * SLOT; }

    /** The y of your own inventory slot {@code slot} (9-35). */
    public int ownY(int slot) { return OWN_Y - cut() + (slot - 9) / 9 * SLOT; }

    /** Accessory places one column holds beside a panel this tall; more columns stand further left. */
    public int columnSlots() { return Math.min(COLUMN_SLOTS, (height() - 2 * COLUMN_CAP) / SLOT); }

    public int columns(int places) { return (places + columnSlots() - 1) / columnSlots(); }

    /** The x, y of the accessory column's place {@code n}. */
    public int columnX(int n) { return COLUMN_X - n / columnSlots() * COLUMN_STEP; }

    public int columnY(int n) { return COLUMN_Y + n % columnSlots() * SLOT; }
}
