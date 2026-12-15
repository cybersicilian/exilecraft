package com.cybersicilian.exile.rules.growth;

/**
 * What a wildflower shows through the year (#1781): bud, bloom, seed head. A flower blooms for its {@link Window} of
 * local months, stands in seed for {@link #SEED_MONTHS} after, and is in bud the rest of the year. The month is the
 * place's own ({@code sky.LocalSeason.month}), so the two hemispheres bloom half a year apart and the deep tropics
 * hold one stage all year. Dye comes from blooms and new plants from seed heads; the client draws the same stage.
 */
public enum BloomStage {
    BUD, BLOOM, SEED;

    /** Months a flower stands in seed after its bloom. */
    public static final int SEED_MONTHS = 3;
    /** Plants a seed head sows when it is picked, at most. */
    public static final int SOWN = 2;

    /** A flower's bloom: the month it opens (0 is the year's first) and how many months it stays open. */
    public record Window(int first, int months) {
        public Window {
            if (first < 0 || months < 1) throw new IllegalArgumentException("a bloom opens in a month of the year and lasts at least one");
        }
    }

    /** The stage in local month {@code month} of a year of {@code monthsInYear}. */
    public static BloomStage at(int month, int monthsInYear, Window w) {
        int since = Math.floorMod(month - w.first(), monthsInYear);
        if (since < w.months()) return BLOOM;
        return since < w.months() + SEED_MONTHS ? SEED : BUD;
    }

    /** What picking it by hand leaves: the flower itself only in bloom. Shears lift a plant whole at any stage. */
    public boolean dropsFlower(boolean shears) {
        return shears || this == BLOOM;
    }

    /** Whether picking it scatters seed: a seed head picked by hand. */
    public boolean sows(boolean shears) {
        return !shears && this == SEED;
    }
}
