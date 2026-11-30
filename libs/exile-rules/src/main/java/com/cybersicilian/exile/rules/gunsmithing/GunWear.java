package com.cybersicilian.exile.rules.gunsmithing;

import com.cybersicilian.exile.rules.forging.ForgeQuality;

/**
 * How a gun wears and fails (docs/guns-and-brewing.md, #491). Each shot wears the bore a step; a gun holds as many
 * shots as its barrel's Tinkers head durability (at least {@value #MIN_SHOTS}), and once worn through it jams on every
 * pull until it is repaired at the gunsmith's vise with its barrel's metal, an ingot giving back a quarter of the
 * whole. A Rough lock (the only grade below Plain) misfires at a set rate, {@value #ROUGH_MISFIRE}; a lock of Plain or
 * better never does.
 */
public final class GunWear {
    public static final int MIN_SHOTS = 50;
    public static final double ROUGH_MISFIRE = 0.15;
    /** An ingot of the barrel's metal mends this share of the gun's shots. */
    static final int INGOTS_TO_MEND = 4;

    private GunWear() {
    }

    /** The shots a gun holds before it is worn through, from its barrel's head durability. */
    public static int shots(double barrelDurability) {
        return Math.max(MIN_SHOTS, (int) Math.round(barrelDurability));
    }

    /** The wear one barrel-metal ingot takes off a gun that holds {@code shots}. */
    public static int mendPerIngot(int shots) {
        return Math.max(1, (shots + INGOTS_TO_MEND - 1) / INGOTS_TO_MEND);
    }

    /**
     * Whether this pull fails: always when the gun is worn through, else with a Rough lock when {@code roll} (uniform
     * in [0, 1)) falls under the misfire rate.
     */
    public static boolean misfires(ForgeQuality lock, int wear, int shots, double roll) {
        return wear >= shots || (lock == ForgeQuality.ROUGH && roll < ROUGH_MISFIRE);
    }
}
