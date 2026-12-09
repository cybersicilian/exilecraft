package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile_core.world.prep.WorldPrep;
import net.minecraft.network.chat.Component;

/**
 * The world-prep bar while the lands are surveyed (LandSurveyor.Progress), so it moves from the first second: the
 * sweep for the regions fills the first share of it, then the lands read the rest. What the survey's threads report is
 * kept packed in one long, the part in the top bits, so the most heard is the furthest on.
 */
final class SurveyBar {
    /** The bar's share the sweep fills, of SCALE. */
    private static final int SWEEP = 400;
    private static final int SCALE = 1000;
    private static final long MASK = (1L << 31) - 1;

    private SurveyBar() {
    }

    /** One report: part 0 the sweep, 1 the lands. */
    static long pack(int part, int done, int total) {
        return (long) part << 62 | (total & MASK) << 31 | done & MASK;
    }

    /** Moves the bar and its line to a packed report; nothing before the first. */
    static void show(WorldPrep.Stage stage, long packed) {
        int total = (int) (packed >>> 31 & MASK);
        if (total <= 0) {
            return;
        }
        int done = (int) Math.min(packed & MASK, total);
        boolean lands = packed >>> 62 == 1;
        long at = lands ? SWEEP + (long) (SCALE - SWEEP) * done / total : (long) SWEEP * done / total;
        stage.progress(at, SCALE);
        stage.detail(lands
                ? Component.translatableWithFallback("exile_legends.ages.lands_read", "Reading the lands: %s of %s regions", done, total)
                : Component.translatableWithFallback("exile_legends.ages.lands_found", "Finding the regions: %s of %s places", done, total));
    }
}
