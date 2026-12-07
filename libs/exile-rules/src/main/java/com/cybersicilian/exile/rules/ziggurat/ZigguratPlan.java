package com.cybersicilian.exile.rules.ziggurat;

import java.util.ArrayList;
import java.util.List;

/**
 * The ziggurat's shape and how each of its floors scales (docs/ziggurat.md). Floor 1 is the base and floor 27 the
 * apex: a stepped pyramid, so each floor is physically smaller than the one below, and harder, with more hazards and
 * better loot. Plain numbers in blocks, relative to the ziggurat's centre column and the top of its plinth.
 */
public final class ZigguratPlan {
    public static final int FLOORS = 27;
    /** A floor's slab plus five blocks of headroom; the next floor's slab is this floor's ceiling. */
    public static final int FLOOR_HEIGHT = 6;
    /** The outside steps in every this many floors, so the exterior reads as nine terraces. */
    public static final int FLOORS_PER_TERRACE = 3;
    /** Floor 1's open half-width (61 blocks across); each floor up loses one block a side, to 9 across at the apex. */
    static final int BASE_INTERIOR = 30;
    /** The base terrace's half-width (69 across); each terrace up steps in by {@link #TERRACE_STEP}. */
    static final int BASE_OUTER = 34;
    static final int TERRACE_STEP = 3;
    /** Monster level at the foot (the bottom of Act 3's band, the Frontier ring) and at the apex. */
    public static final int FOOT_LEVEL = 200, APEX_LEVEL = com.cybersicilian.exile.rules.Scaling.MAX_LEVEL;

    private ZigguratPlan() {
    }

    static void check(int floor) {
        if (floor < 1 || floor > FLOORS) throw new IllegalArgumentException("ziggurat floor " + floor);
    }

    /** Half the floor's open width: |x| and |z| up to this are inside the room. */
    public static int interiorHalf(int floor) {
        check(floor);
        return BASE_INTERIOR + 1 - floor;
    }

    /** The terrace (0 to 8) a floor sits in. */
    public static int terrace(int floor) {
        check(floor);
        return (floor - 1) / FLOORS_PER_TERRACE;
    }

    /** Half the outside width at this floor: the terrace face. The wall is everything between this and the room. */
    public static int outerHalf(int floor) {
        return BASE_OUTER - TERRACE_STEP * terrace(floor);
    }

    /** Half the width of the plinth the ziggurat stands on: the base terrace plus a walk round it. */
    public static int plinthHalf() {
        return BASE_OUTER + 3;
    }

    /** Height of a floor's slab above the plinth top (floor 1's slab is the plinth top). */
    public static int floorY(int floor) {
        check(floor);
        return (floor - 1) * FLOOR_HEIGHT;
    }

    /** The apex roof's height: the slab over floor 27. */
    public static int roofY() {
        return FLOORS * FLOOR_HEIGHT;
    }

    /** The floor whose room holds a height above the plinth (1 to 5 over its slab), or 0 when it is no room's. */
    public static int floorAt(int dy) {
        if (dy < 1 || dy >= roofY()) return 0;
        int floor = dy / FLOOR_HEIGHT + 1;
        return dy % FLOOR_HEIGHT == 0 ? 0 : floor;
    }

    /** True when (dx, dz) is inside the open room of a floor. */
    public static boolean inRoom(int floor, int dx, int dz) {
        int h = interiorHalf(floor);
        return Math.abs(dx) <= h && Math.abs(dz) <= h;
    }

    /**
     * The corner (0 north-east, 1 south-east, 2 south-west, 3 north-west) the stair up from this floor stands in. The
     * order 0, 2, 1, 3 puts each up-stair across the room from the last one's landing, so every floor is crossed.
     */
    public static int stairCorner(int floor) {
        check(floor);
        return new int[] {0, 2, 1, 3}[(floor - 1) % 4];
    }

    /** The x sign of a corner (east is +x). */
    public static int cornerX(int corner) {
        return corner == 0 || corner == 1 ? 1 : -1;
    }

    /** The z sign of a corner (south is +z). */
    public static int cornerZ(int corner) {
        return corner == 1 || corner == 2 ? 1 : -1;
    }

    /** One cell of the stair up from a floor: a step whose block stands {@code rise} over the floor's slab. */
    public record Step(int dx, int dz, int rise) {
    }

    /**
     * The stair up from a floor (none from the apex): two blocks wide, against the room's east or west wall, climbing
     * six steps toward its corner. The sixth sits in the next floor's slab, flush with it, and the next cell on is
     * that floor's own slab, inside the smaller room above.
     */
    public static List<Step> stair(int floor) {
        List<Step> out = new ArrayList<>();
        if (floor >= FLOORS) return out;
        int h = interiorHalf(floor);
        int c = stairCorner(floor);
        int sx = cornerX(c), sz = cornerZ(c);
        for (int rise = 1; rise <= FLOOR_HEIGHT; rise++) {
            for (int col = 1; col <= 2; col++) {
                out.add(new Step(sx * (h - col), sz * (h - 8 + rise), rise));
            }
        }
        return out;
    }

    /**
     * The cells of the next floor's slab cut away over the fourth and fifth steps, for headroom: where the seal sits
     * until the floor is cleared.
     */
    public static List<Step> stairOpening(int floor) {
        List<Step> out = new ArrayList<>();
        for (Step s : stair(floor)) {
            if (s.rise() == 4 || s.rise() == 5) out.add(new Step(s.dx(), s.dz(), FLOOR_HEIGHT));
        }
        return out;
    }

    /** Monsters a floor wakes with: more each floor, never more than the room holds, more for a bigger party. */
    public static int monsters(int floor, int party) {
        int want = (int) Math.round((4 + 2 * floor / 3.0) * (1 + 0.5 * (Math.max(1, party) - 1)));
        int side = 2 * interiorHalf(floor) + 1;
        int room = Math.max(4, side * side / 6);
        return Math.min(want, room);
    }

    /** Health over the monster's own: +12% a floor, 4.1x at the apex. */
    public static double healthFactor(int floor) {
        check(floor);
        return 1 + 0.12 * (floor - 1);
    }

    /** Attack damage over the monster's own: +6% a floor, 2.6x at the apex. */
    public static double damageFactor(int floor) {
        check(floor);
        return 1 + 0.06 * (floor - 1);
    }

    /** Armor points added: one every three floors. */
    public static int armorBonus(int floor) {
        check(floor);
        return (floor - 1) / 3;
    }

    /** Exile level of a floor's monsters: Act 3's foot at floor 1, the top of the scale at the apex. */
    public static int monsterLevel(int floor) {
        check(floor);
        return FOOT_LEVEL + (APEX_LEVEL - FOOT_LEVEL) * (floor - 1) / (FLOORS - 1);
    }

    /** Every ninth floor (9, 18, 27) wakes a champion with a boss bar besides its monsters. */
    public static boolean championFloor(int floor) {
        check(floor);
        return floor % 9 == 0;
    }

    /** Wards to shatter on a floor: one at the foot, six at the top. */
    public static int wards(int floor) {
        check(floor);
        return 1 + (floor - 1) / 5;
    }

    /** Strikes a ward takes before it shatters: three at the foot, seven at the apex. */
    public static int wardHits(int floor) {
        check(floor);
        return 3 + floor / 6;
    }

    /** Hazards laid in a floor when it is built: one at the foot, ten at the apex. */
    public static int hazards(int floor) {
        check(floor);
        return 1 + floor / 3;
    }

    /** The share of a floor's lights that are lit: all of them to floor 12, then fewer, to none from floor 24. */
    public static double lightShare(int floor) {
        check(floor);
        return floor <= 12 ? 1.0 : Math.max(0.0, 1.0 - (floor - 12) / 12.0);
    }

    /** The loot band (1 to 9) of a floor's reward: one per terrace. */
    public static int lootBand(int floor) {
        return terrace(floor) + 1;
    }

    /** What a ward does to anyone near it while it stands; the first floor it can appear on. */
    public enum Ward {
        SEARING(1), SHROUD(4), GRAVE(7), LEADEN(10), HEX(14);

        public final int minFloor;

        Ward(int minFloor) {
            this.minFloor = minFloor;
        }
    }

    /** A hazard laid in a floor; the first floor it can appear on. */
    public enum Hazard {
        SOUL_SAND(1), WEBS(2), MAGMA(5), SOUL_FIRE(8), LAVA_BASIN(11);

        public final int minFloor;

        Hazard(int minFloor) {
            this.minFloor = minFloor;
        }
    }

    /** The wards a floor can raise. */
    public static List<Ward> wardsAt(int floor) {
        check(floor);
        List<Ward> out = new ArrayList<>();
        for (Ward w : Ward.values()) if (floor >= w.minFloor) out.add(w);
        return out;
    }

    /** The hazards a floor can lay. */
    public static List<Hazard> hazardsAt(int floor) {
        check(floor);
        List<Hazard> out = new ArrayList<>();
        for (Hazard h : Hazard.values()) if (floor >= h.minFloor) out.add(h);
        return out;
    }
}
