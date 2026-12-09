package com.cybersicilian.exile.rules.economy;

import com.cybersicilian.exile.rules.calendar.Season;
import com.cybersicilian.exile.rules.sky.LocalSeason;

import java.util.List;

/**
 * The land yields by the month and stores carry the year (docs/seasons.md § N1, N2; #2237, #2238). A land-grown good
 * carries twelve monthly yields, Thaw to Hunger, averaging 1, so a year's total is unchanged and only its timing
 * moves. They apply where the good comes from the land (a town's staples, a trade with no inputs) at the town's local
 * month ({@link LocalSeason}), flattened toward 1 by the place's swing, so the equator's year is even. Spoilage follows
 * the season the same way: a summer store loses its full share, a winter one half. The off-screen rules
 * ({@code libs/exile-sim/rules/src/econ/season.rs}) are the twin; both read {@code economy/seasons.txt}.
 */
public final class SeasonYield {
    /** A trade from the land works its off-season product when its own yields less than this. */
    public static final double OFF_SEASON_BELOW = 0.5;
    /** Share of a good's spoil rate in spring, summer, autumn and winter, before the swing flattens it. */
    private static final double[] SPOIL = {0.75, 1.0, 0.75, 0.5};

    private SeasonYield() {
    }

    /** The yield of a good with {@code curve} (empty: the same all year) in {@code month} (negative: unknown). */
    public static double factor(List<Double> curve, int month, double swing) {
        if (curve == null || curve.isEmpty() || month < 0) return 1;
        double raw = curve.get(Math.floorMod(month, curve.size()));
        return Math.max(0, 1 + (raw - 1) * clamp(swing));
    }

    /** The yield where a town stands; none known (null) is the even year. */
    public static double factor(List<Double> curve, LocalSeason at) {
        return at == null ? 1 : factor(curve, at.month(), at.swing());
    }

    /** What a day's spoil rate is multiplied by in a season, at a place with {@code swing}. */
    public static double spoilScale(Season season, double swing) {
        return season == null ? 1 : 1 + (SPOIL[season.ordinal()] - 1) * clamp(swing);
    }

    public static double spoilScale(LocalSeason at) {
        return at == null ? 1 : spoilScale(at.season(), at.swing());
    }

    /** Whether a trade from the land turns to its off-season product at this yield. */
    public static boolean offSeason(double yield) {
        return yield < OFF_SEASON_BELOW;
    }

    private static double clamp(double swing) {
        return Double.isFinite(swing) ? Math.max(0, Math.min(1, swing)) : 1;
    }
}
