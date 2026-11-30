package com.cybersicilian.exile.rules.automata;

/**
 * Golem automata (Ian, 2026-11-29): a golem works only while a charged Resonance cell sits in the slot on its back.
 * Each golem body brings one verb, taken from its material ({@link Duty}); the cell is the one upkeep they share.
 *
 * <p>Charge is counted in Resonance (R), the pack's one magic unit (docs/progression/magic-roots.md: 1 R = 1 Iron's
 * mana = 100 Botania mana). A full cell is one ordinary mana bar. A golem on duty spends one R per
 * {@link #TICKS_PER_R} ticks of work, so a full cell keeps it going for about {@link #CAPACITY} minutes; a copper
 * golem's powered button press costs one R more.
 *
 * <p>Pure: no Minecraft classes.
 */
public final class Automaton {
    /** R a cell holds: one base mana bar. */
    public static final int CAPACITY = 100;
    /** Ticks of work that spend one R (one minute). */
    public static final int TICKS_PER_R = 1200;
    /** R a powered press costs (the press carries the cell's power into the button). */
    public static final int PRESS_COST = 1;
    /** Botania mana per R. */
    public static final int MANA_PER_R = 100;

    /** What a golem's body does while it is powered. Membership comes from entity type tags, so data can add golems. */
    public enum Duty {
        /** Stone: carries loose items into the stockpile it stands guard over. */
        CARRY,
        /** Copper: presses buttons, and a powered press carries power; it doesn't weather while powered. */
        PRESS,
        /** Iron: keeps a town safe and takes orders from the Command Post. */
        GUARD
    }

    private Automaton() {}

    /** Clamps a stored charge into range. */
    public static int clamp(int charge) {
        return Math.max(0, Math.min(CAPACITY, charge));
    }

    /** Whole R that winding moves from a mana bar holding {@code mana} into a cell holding {@code charge}. */
    public static int wind(int charge, double mana) {
        if (mana < 1) return 0;
        return (int) Math.min(CAPACITY - clamp(charge), Math.floor(mana));
    }

    /** The charge left after spending {@code cost}; never below zero. */
    public static int spend(int charge, int cost) {
        return clamp(charge - Math.max(0, cost));
    }

    /**
     * One step of the work clock. {@code worked} is the ticks of work not yet paid for, plus {@code step} just done;
     * returns {@code [R to spend, ticks still owed]}.
     */
    public static int[] clock(int worked, int step) {
        int total = Math.max(0, worked) + Math.max(0, step);
        return new int[] {total / TICKS_PER_R, total % TICKS_PER_R};
    }

    /** Minutes of work a cell holding {@code charge} has left. */
    public static int minutesLeft(int charge) {
        return clamp(charge) * TICKS_PER_R / 1200;
    }
}
