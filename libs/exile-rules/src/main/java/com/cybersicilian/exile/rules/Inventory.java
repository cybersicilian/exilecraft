package com.cybersicilian.exile.rules;

/**
 * Carried slots (design bible: Inventory; design call 3 in docs/progression/DESIGN-CALLS.md, #16, #95).
 *
 * <p>The player's own inventory is vanilla's 36 slots: the hotbar (0-8) and three main rows (9-35). Only the hotbar and
 * one main row are open at the start (18 slots); perks open the other two ({@link #openRows}, Tailoring's pockets,
 * 2026-11-29). Most growth comes from one worn backpack (Sophisticated
 * Backpacks, in the Curios back slot), whose four tiers add 9, 18, 27 and 36 slots (set in the pack's
 * {@code sophisticatedbackpacks-server.toml}), so the carried total meets the design's steps: {@link #STEP_SLOTS} at
 * the acts in {@link #STEP_ACT}. Rows open from the hotbar upward: the first open row is the bottom one on screen
 * (slots 27-35), then 18-26, then 9-17.
 * Slots outside 0-35 (armour 36-39, offhand 40) are never locked.
 */
public final class Inventory {
    /** Carried slots at each inventory step: own 18, then 18 plus the worn pack's 9, 18, 27 and 36. */
    public static final int[] STEP_SLOTS = {18, 27, 36, 45, 54};
    /** The act each step arrives at (Act 1 leather pack with the Tuned Core, 4 iron, 7 diamond, 9 netherite). */
    public static final int[] STEP_ACT = {0, 1, 4, 7, 9};

    /** Slots in the hotbar and in each main row. */
    public static final int ROW = 9;
    /** First main-inventory slot (the top row on screen). */
    public static final int MAIN_START = 9;
    /** Main rows vanilla gives the player. */
    public static final int MAIN_ROWS = 3;
    /** Main rows open for every player (hotbar plus one row, 18 slots); the backpack carries the rest. */
    public static final int START_ROWS = 1;

    private Inventory() {}

    /** Main rows open with {@code granted} extra rows from perks (operators may set more for testing). */
    public static int openRows(int granted) {
        return clampRows(START_ROWS + Math.max(0, granted));
    }

    /** Carried slots at the latest inventory step reached by {@code act}. */
    public static int slotsForAct(int act) {
        int out = STEP_SLOTS[0];
        for (int i = 0; i < STEP_ACT.length; i++) if (act >= STEP_ACT[i]) out = STEP_SLOTS[i];
        return out;
    }

    /** Carried slots: the open own slots plus whatever the worn pack holds. */
    public static int carried(int rows, int packSlots) {
        return openSlots(rows) + Math.max(0, packSlots);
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
