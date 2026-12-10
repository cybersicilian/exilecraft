package com.cybersicilian.exile.rules.world;

import com.cybersicilian.exile.rules.calendar.Season;

/**
 * The two verbs of the heights over the treeline (docs/biome-expansion.md § 3d, #1668), as rules with no game in them.
 *
 * <p><b>Scree run.</b> Loose scree is a fast way down: someone sprinting downhill over it slides faster the steeper the
 * fall ahead, and sneaking digs the heels in and stops the slide. Up or across the slope it gives nothing.
 *
 * <p><b>Snowmelt.</b> A snowfield in the sun melts to water, so the heights have water: by day under open sky, a snow
 * block fills a bucket or a bottle, except in winter, when it is frozen hard.
 */
public final class Heights {
    /** Speed bonus (a share of base speed) for each block the ground falls ahead, up to {@link #MAX_DROP}. */
    public static final double BONUS_PER_BLOCK = 0.3;
    /** The steepest fall that still adds speed; a cliff is a fall, not a run. */
    public static final int MAX_DROP = 2;

    private Heights() {
    }

    /**
     * The speed bonus a scree run gives, as a share of base speed (0 is none).
     *
     * @param dropAhead how many blocks the ground falls under the next step in the runner's heading (negative climbs)
     */
    public static double screeBonus(boolean onScree, boolean sprinting, boolean sneaking, int dropAhead) {
        if (!onScree || !sprinting || sneaking || dropAhead <= 0) return 0;
        return Math.min(dropAhead, MAX_DROP) * BONUS_PER_BLOCK;
    }

    /** Whether a snowfield gives water now: by day, under open sky, and not in winter. */
    public static boolean meltsNow(Season season, boolean day, boolean openSky) {
        return day && openSky && season != Season.WINTER;
    }
}
