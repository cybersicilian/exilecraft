package com.cybersicilian.exile.rules;

import com.cybersicilian.exile.rules.RoomClimate.Outdoor;
import com.cybersicilian.exile.rules.RoomClimate.Warmth;
import com.cybersicilian.exile.rules.RoomClimate.Wetness;

/**
 * In a dry place, watering a field costs water (#475, docs/irrigation-and-water.md). Pure rule, no Minecraft.
 *
 * <p>Where the outdoor band is {@link Wetness#DRY}, a crop on unwatered farmland is {@link Field#PARCHED} and grows
 * at {@link Tuning#parchedGrowth} of its speed, unless it is a dry-band crop. A {@link Field#WATERED} crop grows at
 * full speed and every stage it grows draws {@link Tuning#stageMb} (times {@link Tuning#hotFactor} in a hot place)
 * from the water that waters it. Draws add up in a ledger per area ({@link #drink}); each time the ledger reaches a
 * whole {@link Tuning#sourceMb} one still water block is drunk dry, so a water block is always whole (picking it up
 * gives the bucket that is really there) and the water spent matches the stages grown. In moderate and wet places a
 * field is {@link Field#UNTOUCHED}: rain waters it and nothing is drawn.
 */
public final class Irrigation {
    private Irrigation() {}

    /** The numbers, from Core's finite-world table ({@code irrigation}). */
    public record Tuning(double parchedGrowth, int stageMb, double hotFactor, int sourceMb) {
        public static final Tuning DEFAULTS = new Tuning(1.0 / 3.0, 25, 1.5, 1000);

        public Tuning {
            parchedGrowth = Math.max(0, Math.min(1, parchedGrowth));
            stageMb = Math.max(0, stageMb);
            hotFactor = Math.max(0, hotFactor);
            sourceMb = Math.max(1, sourceMb);
        }
    }

    /** What the rule makes of one crop on farmland. */
    public enum Field {
        /** Not a dry place, or a dry-band crop: vanilla growth, no draw. */
        UNTOUCHED,
        /** A dry place, water near: full speed, each stage draws water. */
        WATERED,
        /** A dry place, no water near: slow. */
        PARCHED
    }

    /** The field a crop is in, from the climate outside, whether it is a dry-band crop and whether water is near. */
    public static Field field(Outdoor outdoor, boolean dryCrop, boolean watered) {
        if (dryCrop || Wetness.of(outdoor.humidity()) != Wetness.DRY) return Field.UNTOUCHED;
        return watered ? Field.WATERED : Field.PARCHED;
    }

    /** The share of vanilla's growth a crop keeps: 1, or {@link Tuning#parchedGrowth} when parched. */
    public static double growth(Field field, Tuning t) {
        return field == Field.PARCHED ? t.parchedGrowth() : 1.0;
    }

    /**
     * Whether a growth vanilla would allow is held back. {@code roll} is uniform in [0, 1); a parched crop keeps
     * vanilla's growth only when the roll falls under {@link #growth}, so it grows at that share of its speed.
     */
    public static boolean holdsBack(Field field, Tuning t, double roll) {
        return roll >= growth(field, t);
    }

    /** mB one stage draws: {@link Tuning#stageMb}, times {@link Tuning#hotFactor} when the place is hot. */
    public static int stageDraw(Outdoor outdoor, Tuning t) {
        double mb = t.stageMb();
        if (Warmth.of(outdoor.tempC()) == Warmth.HOT) mb *= t.hotFactor();
        return (int) Math.round(mb);
    }

    /** An area's water ledger after a draw: what is still owed, and how many whole water blocks it drank. */
    public record Drink(int owedMb, int sourcesDrunk) {}

    /** Adds {@code drawMb} to what the area already owes and takes whole water blocks out of it. */
    public static Drink drink(int owedMb, int drawMb, Tuning t) {
        long total = (long) Math.max(0, owedMb) + Math.max(0, drawMb);
        return new Drink((int) (total % t.sourceMb()), (int) (total / t.sourceMb()));
    }

    /** An olla waters at this share of a ditch's draw: it seeps only what the roots beside it pull (step 3). */
    public static final double OLLA_SHARE = 0.4;
    /** One dissolved amendment feeds this many stages through a drip line (step 4, fertigation). */
    public static final int FERTIGATION_DOSES = 16;

    /** mB a stage draws from an olla beside the crop: {@link #OLLA_SHARE} of the stage's draw, never under 1. */
    public static int ollaDraw(int stageDrawMb) {
        return stageDrawMb <= 0 ? 0 : Math.max(1, (int) Math.round(stageDrawMb * OLLA_SHARE));
    }

    /**
     * What a waterer beside the crop pays of one stage's draw. {@code heldMb} is the water in it, {@code wantMb} what
     * the stage draws from it (an olla's {@link #ollaDraw}, a drip line's whole draw). Returns the mB it gives and the
     * mB of the stage's draw still to be found elsewhere: nothing when it paid in full, else the unpaid share of
     * {@code stageDrawMb}.
     */
    public static Paid payFromWaterer(int stageDrawMb, int wantMb, int heldMb) {
        if (stageDrawMb <= 0 || wantMb <= 0) return new Paid(0, Math.max(0, stageDrawMb));
        int given = Math.max(0, Math.min(wantMb, heldMb));
        int left = given >= wantMb ? 0 : (int) Math.round(stageDrawMb * (1.0 - (double) given / wantMb));
        return new Paid(given, left);
    }

    /** A waterer's payment: what it gave, and what of the stage's draw is left to find. */
    public record Paid(int givenMb, int leftMb) {}

    /**
     * Fertigation: the dose one stage carries to one soil from an amendment dissolved in a drip line. Spread by hand
     * the amendment gives {@code add} to each of the {@code soils} soils it covers; dissolved, the same total goes out
     * over {@link #FERTIGATION_DOSES} stages, each component capped at 1.
     */
    public static SoilNutrients fertigationDose(SoilNutrients add, int soils) {
        double k = Math.max(1, soils) / (double) FERTIGATION_DOSES;
        return new SoilNutrients(Math.min(1, add.nitrogen() * k), Math.min(1, add.phosphorus() * k),
                Math.min(1, add.potassium() * k));
    }

    /** How many stages one still water block grows at this draw (for the readout and the tests). */
    public static int stagesPerSource(Outdoor outdoor, Tuning t) {
        int draw = stageDraw(outdoor, t);
        return draw == 0 ? Integer.MAX_VALUE : (t.sourceMb() + draw - 1) / draw;
    }
}
