package com.cybersicilian.exile.rules.defence;

import java.util.List;
import java.util.Map;

/**
 * Which side of a town a wave strikes (docs/invasions-and-defense.md: waves come from different sides, so one wall isn't
 * enough). Sides are eighths of a turn counted from the side the herald named, which the first wave keeps. Each wave
 * after it comes from another side than the wave before, the one its roles pull hardest ({@link #pull}): fighters where
 * they can walk in under the fewest guns over the fewest traps, climbers where the wall has no lip, sappers where its
 * footing is shallow, unless the town lured it to a side of its choosing (#1912).
 * Where the walls don't choose (an unread edge, no walls yet, every side alike) it steps {@link #STEP} eighths round, the
 * 135 degrees waves have always turned, so a town with no walls sees the waves come as before. No Minecraft types.
 */
public final class Approach {
    /** Sides round a town: eighths of a turn. */
    public static final int SIDES = 8;
    /** The turn between waves where the walls don't choose: three eighths, 135 degrees. */
    public static final int STEP = 3;
    /** Pulls closer than this are equal. */
    static final double EVEN = 1e-9;

    private Approach() {
    }

    /** The angle (radians, 0 east, as {@code first}) of {@code side} eighths round from the herald's {@code first}. */
    public static double angle(double first, int side) {
        return first + Math.floorMod(side, SIDES) * (Math.PI * 2 / SIDES);
    }

    /**
     * How hard a wave pulls toward one stretch: each role's pull ({@link WeakPoints#pull}) weighed by the points it
     * brings. A wave of nothing pulls {@link WeakPoints#UNREAD}.
     */
    public static double pull(Map<RaidRole, Integer> points, Front f) {
        double sum = 0, weight = 0;
        for (Map.Entry<RaidRole, Integer> e : points.entrySet()) {
            int p = Math.max(0, e.getValue());
            sum += p * WeakPoints.pull(e.getKey(), f);
            weight += p;
        }
        return weight == 0 ? WeakPoints.UNREAD : sum / weight;
    }

    /**
     * The side a nightly band musters on (#1911): the stretch its roles pull hardest toward among all eight, so a band
     * finds the town's least-ready side as an invasion's later waves do; -1 when the edge wasn't read or every side
     * pulls alike (the band keeps its own side then).
     */
    public static int weakest(List<Front> fronts, Map<RaidRole, Integer> points) {
        if (fronts.size() != SIDES) return -1;
        int best = -1;
        double most = -1, least = Double.MAX_VALUE;
        for (int s = 0; s < SIDES; s++) {
            double p = pull(points, fronts.get(s));
            least = Math.min(least, p);
            if (p > most + EVEN) {
                best = s;
                most = p;
            }
        }
        return most - least <= EVEN ? -1 : best;
    }

    /** The side (eighths round from {@code first}) nearest the bearing {@code angle} (radians, 0 east). */
    public static int nearest(double first, double angle) {
        return Math.floorMod((int) Math.round((angle - first) / (Math.PI * 2 / SIDES)), SIDES);
    }

    /**
     * As {@link #side(int, int, List, Map)}, with a lure (#1912): a side the town drew the next wave to (an alarm bell
     * rung by hand, arrow or wire), or -1. A lure turns any wave after the herald's first, even back to the side the
     * last came from: the town chose where to fight.
     */
    public static int side(int wave, int last, List<Front> fronts, Map<RaidRole, Integer> points, int lure) {
        if (wave > 0 && lure >= 0 && lure < SIDES) return lure;
        return side(wave, last, fronts, points);
    }

    /**
     * The side wave {@code wave} (from 0) strikes: the herald's (0) for the first; after it, not {@code last} (the side
     * the wave before came from), the side its {@code points} pull hardest among the town's {@code fronts} (eight, from
     * the herald's side; any other count is unread), ties going to the side met first stepping {@link #STEP} eighths at
     * a time from {@code last}.
     */
    public static int side(int wave, int last, List<Front> fronts, Map<RaidRole, Integer> points) {
        if (wave <= 0) return 0;
        boolean read = fronts.size() == SIDES;
        int best = -1;
        double most = -1;
        for (int k = 1; k < SIDES; k++) {
            int s = Math.floorMod(last + STEP * k, SIDES);
            double p = read ? pull(points, fronts.get(s)) : 0;
            if (p > most + EVEN) {
                best = s;
                most = p;
            }
        }
        return best;
    }
}
