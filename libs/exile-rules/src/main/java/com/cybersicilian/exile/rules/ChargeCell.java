package com.cybersicilian.exile.rules;

/**
 * Charge cells (#1173; docs/ammo-and-turrets.md, "Charge cells"): the third kind of ammunition, beside arrows and
 * bullets. A cell rides the bullet slots ({@link Ammo.Kind#BULLETS}) or the bag and feeds a cell-fed gun (one with a
 * Coil barrel, docs/gun-forms.md) with charge in place of rounds. Any FE charger fills it like a battery (Act 3: Create
 * Crafts &amp; Additions' tesla coil); a shot spends {@link #PER_ROUND}. A spent cell is kept, never used up, so the
 * ammo of a cell-fed gun is the base's grid. Pure rules, no game types.
 */
public final class ChargeCell {
    /** FE a full cell holds: {@value} / {@link #PER_ROUND} = forty shots. */
    public static final int CAPACITY = 20_000;
    /** FE one shot costs. */
    public static final int PER_ROUND = 500;
    /** FE a charger may push into a cell per tick: an empty cell fills in a second at most. */
    public static final int MAX_RECEIVE = 1_000;

    private ChargeCell() {}

    /** Whole shots a cell holding {@code energy} gives. */
    public static int rounds(int energy) {
        return Math.max(0, energy) / PER_ROUND;
    }

    /** How many of {@code wanted} shots a cell holding {@code energy} gives. */
    public static int shots(int energy, int wanted) {
        return Math.max(0, Math.min(rounds(energy), wanted));
    }

    /** The cell's energy after firing {@code shots} shots from it (never below zero). */
    public static int afterShots(int energy, int shots) {
        return Math.max(0, energy - Math.max(0, shots) * PER_ROUND);
    }

    /** The charge bar's width out of {@code width} pixels. */
    public static int bar(int energy, int width) {
        return Math.max(0, Math.min(width, Math.round((float) width * energy / CAPACITY)));
    }
}
