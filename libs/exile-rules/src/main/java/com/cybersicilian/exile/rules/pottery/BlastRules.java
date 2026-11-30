package com.cybersicilian.exile.rules.pottery;

import com.cybersicilian.exile.rules.HeatLevel;

/**
 * The blast furnace's heat (design: docs/progression/vanilla-rework.md, section 2). Burning coke with air blown in
 * climbs toward white heat; coke without a blast smoulders down toward a dull red; with no fuel the hearth cools to
 * cold. Ore turns to metal only at white heat, which is {@link HeatLevel#HOT}.
 */
public final class BlastRules {
    private BlastRules() {}

    public static final double AMBIENT = 20, SMOULDER = 700, PEAK = 1500;
    /** Degrees per tick: up with a blast, down without. */
    public static final double RISE = 2.0, COOL = 1.0;
    /** Ticks of blast one bellows pump gives, and the most it can bank. */
    public static final int PUMP_TICKS = 60, MAX_BLAST = 240;
    /** Fuel energy burnt per tick while the blast runs (a smoulder burns a quarter of that). */
    public static final int BURN_PER_TICK = 4;
    /** Ticks at white heat for one item of ore. */
    public static final int SMELT_TICKS = 200;
    /** Shaft height limits, and charge it holds per block of height. */
    public static final int MIN_HEIGHT = 3, MAX_HEIGHT = 8, CHARGE_PER_BLOCK = 8;

    /** One tick of temperature: {@code blowing} is a live blast with fuel, {@code burning} is any fuel left. */
    public static double step(double celsius, boolean blowing, boolean burning) {
        if (blowing) return Math.min(PEAK, celsius + RISE);
        // Without a blast nothing warms: a hot charge cools to a smoulder and holds there; cold coke stays cold.
        double floor = burning ? SMOULDER : AMBIENT;
        return celsius > floor ? Math.max(floor, celsius - COOL) : Math.max(AMBIENT, celsius);
    }

    /** The hearth's glow, 0 dark to 3 white. */
    public static int stage(double celsius) {
        if (celsius >= HeatLevel.HOT.celsius()) return 3;
        if (celsius >= 1000) return 2;
        if (celsius >= 500) return 1;
        return 0;
    }

    /** The heat rung it reaches, or null when it is below fire. */
    public static HeatLevel level(double celsius) {
        HeatLevel best = null;
        for (HeatLevel h : HeatLevel.values()) if (celsius >= h.celsius()) best = h;
        return best;
    }

    /** Whether ore turns to metal now. */
    public static boolean smelting(double celsius) {
        return celsius >= HeatLevel.HOT.celsius();
    }

    /** Items worked at once: one per two blocks of shaft, at least one. */
    public static int parallel(int height) {
        return Math.max(1, height / 2);
    }

    public static int capacity(int height) {
        return Math.max(0, height) * CHARGE_PER_BLOCK;
    }

    /** The blast banked after a pump. */
    public static int pump(int blast) {
        return Math.min(MAX_BLAST, Math.max(0, blast) + PUMP_TICKS);
    }
}
