package com.cybersicilian.exile.rules.ziggurat;

import java.util.ArrayList;
import java.util.List;

/**
 * What a floor asks of the party before it is still (docs/ziggurat.md § Trials). Not every floor is a fight:
 *
 * <ul>
 *   <li>COMBAT: the floor's theme of monsters and its wards.</li>
 *   <li>PARKOUR: the floor is sinking sand that drops you to the floor below; stepping stones lead to a glyph plate.</li>
 *   <li>GLYPHS: a panel of glyphs on the north wall, scrambled; pressing one flips it and its neighbours, and every
 *       glyph must burn at once (Lights Out).</li>
 * </ul>
 *
 * One trial a floor to floor 9, two to 18, all three above, so the deep floors stack them (a puzzle with monsters at
 * your back). The kinds rotate floor by floor from a seeded start, so the first floors show each; floor 1 and the
 * champion floors (9, 18, 27) always fight. Parkour needs a room wide enough to keep its islands apart, so it stops
 * where the rooms get small.
 */
public final class ZigguratTrials {
    public enum Trial { COMBAT, PARKOUR, GLYPHS }

    /** Parkour needs at least this interior half-width (floors 1 to 21). */
    public static final int PARKOUR_MIN_HALF = 10;

    private static final Trial[] RING = {Trial.PARKOUR, Trial.GLYPHS, Trial.COMBAT};

    private ZigguratTrials() {
    }

    public static boolean parkourFits(int floor) {
        return ZigguratPlan.interiorHalf(floor) >= PARKOUR_MIN_HALF;
    }

    /** How many trials a floor sets, before parkour drops out of small rooms. */
    public static int count(int floor) {
        return floor < 10 ? 1 : floor < 19 ? 2 : 3;
    }

    /** The floor's trials, the first of them the one its title names. */
    public static List<Trial> of(long seed, int floor) {
        if (floor == 1) {
            return List.of(Trial.COMBAT);
        }
        int start = (int) Math.floorMod(seed, 3L);
        List<Trial> order = new ArrayList<>();
        for (int i = 0; i < RING.length; i++) {
            order.add(RING[(floor + start + i) % RING.length]);
        }
        if (!parkourFits(floor)) {
            order.remove(Trial.PARKOUR);
        }
        if (ZigguratPlan.championFloor(floor)) {
            order.remove(Trial.COMBAT);
            order.add(0, Trial.COMBAT);
        }
        return List.copyOf(order.subList(0, Math.min(count(floor), order.size())));
    }

    /** A bit per trial, for remembering which of the floor's trials are done. */
    public static int bit(Trial t) {
        return 1 << t.ordinal();
    }

    /** True when every one of the floor's trials is in the done mask. */
    public static boolean allDone(List<Trial> trials, int done) {
        for (Trial t : trials) {
            if ((done & bit(t)) == 0) {
                return false;
            }
        }
        return true;
    }
}
