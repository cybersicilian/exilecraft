package com.cybersicilian.exile.rules;

/**
 * Inventory slots by the best pack frame owned (design bible: Inventory). Index = frame tier 0..4.
 *
 * <p>The player's own inventory is vanilla's 36 slots: the hotbar (0-8) and three main rows (9-35). At Act 0 only the
 * hotbar and one main row are open (18 slots); the other rows are locked until a pack frame opens them. Rows open
 * from the hotbar upward: the first open row is the bottom one on screen (slots 27-35), then 18-26, then 9-17.
 * Slots outside 0-35 (armour 36-39, offhand 40) are never locked. Past 36 slots the growth is the worn backpack,
 * not more rows here.
 */
public final class Inventory {
    public static final int[] SLOTS_BY_FRAME = {18, 27, 36, 45, 54};
    public static final int[] FRAME_ACT = {0, 1, 4, 7, 9};

    /** Slots in the hotbar and in each main row. */
    public static final int ROW = 9;
    /** First main-inventory slot (the top row on screen). */
    public static final int MAIN_START = 9;
    /** Main rows vanilla gives the player. */
    public static final int MAIN_ROWS = 3;
    /** Main rows open at the start (Act 0: hotbar plus one row). */
    public static final int START_ROWS = 1;

    private Inventory() {}

    public static int slots(int frameTier) {
        return SLOTS_BY_FRAME[Math.max(0, Math.min(SLOTS_BY_FRAME.length - 1, frameTier))];
    }

    /** Main rows a frame tier opens in the player's own inventory: 1, 2, then 3 (the rest is the backpack). */
    public static int mainRows(int frameTier) {
        return clampRows(slots(frameTier) / ROW - 1);
    }

    public static int clampRows(int rows) {
        return Math.max(0, Math.min(MAIN_ROWS, rows));
    }

    /** Open slots in the player's own inventory (hotbar plus open rows). */
    public static int openSlots(int rows) {
        return ROW + clampRows(rows) * ROW;
    }

    /** Whether inventory slot {@code slot} can hold items when {@code rows} main rows are open. */
    public static boolean isOpen(int slot, int rows) {
        if (slot < MAIN_START || slot >= MAIN_START + MAIN_ROWS * ROW) return true;
        int screenRow = (slot - MAIN_START) / ROW;          // 0 = top row on screen, 2 = the row above the hotbar
        int fromHotbar = MAIN_ROWS - 1 - screenRow;          // 0 = the row above the hotbar
        return fromHotbar < clampRows(rows);
    }

    /** The locked slot indices for {@code rows} open main rows, in ascending order. */
    public static int[] lockedSlots(int rows) {
        int[] out = new int[(MAIN_ROWS - clampRows(rows)) * ROW];
        int n = 0;
        for (int s = MAIN_START; s < MAIN_START + MAIN_ROWS * ROW; s++) if (!isOpen(s, rows)) out[n++] = s;
        return out;
    }
}
