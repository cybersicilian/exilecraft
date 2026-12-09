package com.cybersicilian.exile.rules.work;

import com.cybersicilian.exile.rules.HeatLevel;

/**
 * The evaporation tower (#2341, docs/multiblocks.md § Mekanism and Industrial Foregoing, formed): Act 5, lithium's first
 * act. Brine goes in at the base and is distilled up the tower's glass stages over a heated hearth; the taller the tower
 * and the hotter its hearth, the more brine boils off a cycle. What boils off leaves its salt behind, a salt every
 * {@link #SALT_MB}, and a lithium dust every {@link #LITHIUM_MB}. The salt that went into the brine comes back, so
 * the tower takes nothing but brine and heat; the superheated mixer's route (#946) spends salt for a chance of lithium.
 * Pure rule, no Minecraft.
 */
public final class Evaporation {
    /** Whole tower heights that form, hearth layer and cap included (one template each, group {@code evaporation_tower}). */
    public static final int[] HEIGHTS = {4, 6, 8};
    /** Ticks between cycles. */
    public static final int CYCLE_TICKS = 20;
    /** Brine boiled off a cycle by one stage over one rung of heat. */
    public static final int MB_PER_STAGE = 25;
    /** Brine boiled off for one salt left behind: the bucket the brine mixer took one salt into. */
    public static final int SALT_MB = 1000;
    /** Brine boiled off for one lithium dust: the mixer's one in four a bucket, made certain. */
    public static final int LITHIUM_MB = 4000;
    /** Brine the inlet holds. */
    public static final int TANK_MB = 16000;

    /** What one cycle left: the new count boiled since the last lithium, and the salt and lithium it crystallised. */
    public record Boil(int boiled, int salt, int lithium) {}

    private Evaporation() {}

    /** Glass stages in a tower {@code height} tall: all but the hearth layer and the cap. */
    public static int stages(int height) {
        return Math.max(0, height - 2);
    }

    /** Heat rungs a hearth gives: none at 0, a fire 1, hot (Create's heated) 2, blazing (superheated) 3, starfire 4. */
    public static int rungs(HeatLevel heat) {
        return heat == null ? 0 : heat.ordinal() + 1;
    }

    /** Brine a cycle boils off with {@code stages} stages over {@code rungs} rungs of heat; none without both. */
    public static int rate(int stages, int rungs) {
        return MB_PER_STAGE * Math.max(0, stages) * Math.max(0, rungs);
    }

    /**
     * Boils {@code mb} more brine on top of {@code boiled} (the count since the last lithium, below {@link #LITHIUM_MB}):
     * a salt for every {@link #SALT_MB} mark crossed, a lithium for every {@link #LITHIUM_MB}.
     */
    public static Boil boil(int boiled, int mb) {
        int before = Math.max(0, boiled), after = before + Math.max(0, mb);
        int salt = after / SALT_MB - before / SALT_MB;
        int lithium = after / LITHIUM_MB - before / LITHIUM_MB;
        return new Boil(after % LITHIUM_MB, salt, lithium);
    }
}
