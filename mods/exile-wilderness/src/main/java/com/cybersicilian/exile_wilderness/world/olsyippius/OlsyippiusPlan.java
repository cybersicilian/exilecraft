package com.cybersicilian.exile_wilderness.world.olsyippius;

/**
 * The plan of Olsyippius (docs/places/olsyippius.md, #2265), free of Minecraft so a test can walk it: x is east and z
 * south of the stack's axis, y is the world's. From the sea up:
 *
 * <ul>
 *   <li>the <b>harbour</b>: a quay round the stack's foot ({@link #QUAY}), four piers on the compass points;</li>
 *   <li>the <b>stack</b>: a drum of rock to {@link #CITY}, four ramps of half steps round its face from the quay to
 *   the city's gates ({@link #ramp}), and the sea gate's tunnel to the lift under the spire;</li>
 *   <li>the <b>city</b>: a lower town and a top terrace inside a wall, planned by the capitals' planner (style {@code olsyippius});</li>
 *   <li>the <b>spire</b>: a needle from {@link #BASE} to the crown's deck at {@link #CROWN}, a stair of half steps
 *   winding up inside it round the lifts' shafts ({@link #steps});</li>
 *   <li>the <b>crown</b>: the deck in the Welkin, over the cloud.</li>
 * </ul>
 *
 * The stair comes round to the south every {@link #STEPS} steps, {@link #TURN} blocks up, at a whole block: there are
 * the lifts' landings and the balconies' doors ({@link #landing}).
 */
public final class OlsyippiusPlan {
    public static final int WATER = 63;
    /** Rock is laid from here up: under any sea bed the search accepts. */
    public static final int BED = 12;
    /** Where you stand on the quay and the piers. */
    public static final int QUAY = 68;
    /** Where you stand on the stack's top, outside the city's wall, and at the city's gates. */
    public static final int CITY = 96;
    /** The city's wall, as its style says (exile/quarters/olsyippius.json "radius"). */
    public static final int CITY_RADIUS = 62;
    /** The drum's face. */
    public static final int DRUM = 67;
    /** The ramps' shelf runs from the drum's face to here, and its rim one further. */
    public static final int SHELF = 70;
    public static final int RIM = 71;
    public static final int QUAY_EDGE = 86;
    public static final int PIER_END = 108;
    public static final int PIER_HALF = 2;
    /** Half steps in a ramp: the quay to the city. */
    public static final int RAMP_STEPS = (CITY - QUAY) * 2;
    /** The angle of one of a ramp's steps: 1.6 blocks along the drum's face. */
    public static final double RAMP_ARC = 1.6 / DRUM;

    /** Where you stand at the spire's door: the city's top terrace, one step (its style's "step") over the lower town. */
    public static final int BASE = CITY + 8;
    /** Where you stand on the crown's deck. */
    public static final int CROWN = 301;
    /** The core (lift shafts and newel) is inside this radius, the stair's lane from it to {@link #LANE}. */
    public static final int CORE = 6;
    public static final int LANE = 9;
    /** The spire's radius at its foot and under the crown. */
    public static final int FOOT = 15;
    public static final int NECK = 11;
    public static final int DECK = 14;
    /** Steps in one turn of the stair, and the step that faces due south. */
    public static final int STEPS = 21;
    public static final int SOUTH = 5;
    /** Blocks the stair climbs between two landings (a turn of half steps, twice). */
    public static final int TURN = STEPS;
    /** The lifts on the axis, each {bottom, head}: the sea gate to the spire's door, then two up the spire. */
    public static final int[][] LIFTS = {{QUAY, BASE}, {landing(1), landing(4)}, {landing(5), landing(7)}};
    /** The balconies: landings with a door in the spire's south wall. */
    public static final int[] BALCONIES = {landing(2), landing(3), landing(6), landing(8)};
    /** All of it lies within this of the axis. */
    public static final int REACH = PIER_END + 2;
    public static final int TOP = CROWN + 14;

    private OlsyippiusPlan() {
    }

    /** The {@code m}th landing over the spire's door: where the stair faces south at a whole block. */
    public static int landing(int m) {
        return BASE + TURN * m;
    }

    /** The bearing of a column from the axis, 0 east and growing through south, in [0, 2 pi). */
    public static double angle(int x, int z) {
        double t = Math.atan2(z, x);
        return t < 0 ? t + 2 * Math.PI : t;
    }

    public static boolean lane(int x, int z) {
        double r = Math.hypot(x, z);
        return r >= CORE && r < LANE;
    }

    /** Which of a turn's steps a column of the lane is. */
    public static int step(int x, int z) {
        return Math.min(STEPS - 1, (int) (angle(x, z) / (2 * Math.PI / STEPS)));
    }

    /**
     * The step of a lane column in the stair's {@code turn}th turn: how high you stand on it, in half blocks, or -1
     * when the stair has no step there (before its first step, on the floor at the door, or past the crown).
     */
    public static int surface(int x, int z, int turn) {
        int half = step(x, z) + STEPS * turn - SOUTH;
        int s = 2 * BASE + half;
        return half < 0 || s > 2 * CROWN ? -1 : s;
    }

    /** The spire's outer radius at a height. */
    public static double needle(int y) {
        if (y <= BASE) {
            return FOOT;
        }
        return FOOT - (double) (FOOT - NECK) * Math.min(1.0, (double) (y - BASE) / (CROWN - BASE));
    }

    public static boolean shelf(int x, int z) {
        double r = Math.hypot(x, z);
        return r >= DRUM && r < SHELF;
    }

    /**
     * How high you stand at a bearing on the ramps' shelf, in half blocks: each ramp leaves a city gate (a compass
     * point) level for three steps before it, then goes down clockwise a half block a step to the quay; between a
     * ramp's foot and the next gate's landing the shelf is quay.
     */
    public static int ramp(double bearing) {
        for (int i = 0; i < 4; i++) {
            double rel = bearing - i * Math.PI / 2;
            rel -= Math.floor(rel / (2 * Math.PI)) * 2 * Math.PI;
            if (rel > 2 * Math.PI - 3 * RAMP_ARC) {
                return 2 * CITY;
            }
            int n = (int) (rel / RAMP_ARC);
            if (n <= RAMP_STEPS) {
                return 2 * CITY - n;
            }
        }
        return 2 * QUAY;
    }

    public static int ramp(int x, int z) {
        return ramp(angle(x, z));
    }

    /** A pier's deck: out along a compass point from the quay's edge. */
    public static boolean pier(int x, int z) {
        int along = Math.max(Math.abs(x), Math.abs(z));
        int across = Math.min(Math.abs(x), Math.abs(z));
        return across <= PIER_HALF && along <= PIER_END && Math.hypot(x, z) >= QUAY_EDGE;
    }
}
