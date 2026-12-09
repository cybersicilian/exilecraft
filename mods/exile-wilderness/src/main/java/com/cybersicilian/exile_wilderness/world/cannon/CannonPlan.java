package com.cybersicilian.exile_wilderness.world.cannon;

/**
 * Where everything in the Stellar Cannon's overworld section stands (docs/stellar-cannon.md): the muzzle of the cannon
 * whose bore is the south pole's shaft, the Rising, and the Vigil, the ring city of Maserrinth's acolytes round it.
 * Coordinates are blocks from the bore's axis: x east, z south, y absolute. Radii are measured from block centres, so a
 * radius of 14.5 takes in the columns whose centres lie within it.
 *
 * <p>From the axis outward: the bore with the rifling's ledge spiralling up it; the barrel, rising out of the sea to
 * the crown and its four chargers; the footing round its foot; the moat, crossed by three bridges; the Kneeling Ring;
 * four terraces stepping down toward the sea, each a promenade and a row of houses; the sea wall and its gate. Pure
 * numbers, so {@code CannonPlanTest} holds them without a game.
 */
public final class CannonPlan {
    private CannonPlan() {
    }

    // ---- where it stands ------------------------------------------------------------------------------------------

    /** The bore's axis: due south of the Foundry on the prime meridian, 143 blocks short of the south pole. */
    public static final int CENTRE_X = 0;
    public static final int CENTRE_Z = 9876;
    /** The farthest any block stands from the axis. A structure's pieces must lie within 8 chunks of its start. */
    public static final double EDGE = 124.5;

    /** The sea's top water block, and the bottom of the barrel (the bedrock below it is left as it is). */
    public static final int WATER = 62;
    public static final int BASE = -62;

    // ---- the bore and barrel ----------------------------------------------------------------------------------------

    public static final double BORE = 14.5;
    public static final double BARREL = 23.5;
    /** The bore's floor (top block), the pool on it, and the tompion's dais in the pool's middle. */
    public static final int FLOOR = -58;
    public static final int POOL_TOP = -56;
    public static final double TOMPION = 4.5;
    /** The crown: the muzzle's face, walked at y 119. */
    public static final int CROWN = 118;
    /** The muzzle ring, one block proud of the barrel over its top courses. */
    public static final int MUZZLE_RING = 112;
    /** The verdigris bands round the barrel. */
    public static final int[] BANDS = {86, 98, 110};

    /** The rifling's ledge: a walk 3 wide inside the bore wall, one turn per PITCH blocks, from the pool to the crown. */
    public static final double LEDGE_IN = 11.5;
    public static final double PITCH = 36;
    public static final double LEDGE_BOTTOM = POOL_TOP + 1;
    public static final double CROWN_WALK = CROWN + 1;
    /** The last stretch of both climbs runs level, so the crown can be stepped onto (bearings LANDING to 360). */
    public static final double LANDING = 352;

    /** The four chargers on the crown, where the keys go (Act 10), on the diagonals so the climbs arrive clear. */
    public static final int[] CHARGERS = {45, 135, 225, 315};
    public static final double CHARGER_R = 19;

    // ---- round the foot ---------------------------------------------------------------------------------------------

    /** The footing: a collar round the barrel's foot, walked at DECK + 1, as are the bridges and the Kneeling Ring. */
    public static final double FOOTING = 28.5;
    public static final int DECK = 82;
    /** The stair round the barrel's outside, from the footing at bearing 0 one turn clockwise to the crown. */
    public static final double STAIR_OUT = 27;
    /** The moat between the footing and the city, and the bridges over it (none south: the Bell lies there). */
    public static final double MOAT = 40;
    public static final int[] BRIDGES = {0, 90, 270};
    public static final double BRIDGE_HALF = 2.5;
    public static final double PIER_IN = 32.5;
    public static final double PIER_OUT = 35.5;

    // ---- the Vigil --------------------------------------------------------------------------------------------------

    /** Ring boundaries outward: the Kneeling Ring from MOAT, then four terraces, then the sea wall. */
    public static final double[] RINGS = {MOAT, 50, 68, 86, 104, 116};
    /** Each ring's top block: the Kneeling Ring highest, each terrace 4 lower, so the city steps down to the sea. */
    public static final int[] TOPS = {DECK, 78, 74, 70, 66};
    public static final double WALL_IN = 116;
    public static final double WALL_OUT = 122;
    public static final int WALL_TOP = 76;
    /** The eight streets out from the Kneeling Ring to the wall, and how wide each is either side of its line. */
    public static final int SPOKES = 8;
    public static final double SPOKE_HALF = 2.5;
    /** Each terrace's promenade along its inner edge, and the stair that climbs from it at each street (8 half steps). */
    public static final double PROMENADE = 4;
    public static final int STAIR_RUN = 8;
    /** A house's walls rise this far above its terrace; about this much arc per house. */
    public static final int HOUSE_HIGH = 5;
    public static final double HOUSE_ARC = 10;
    /** Wall towers on the streets' lines, and the gate's pair flanking the north street. */
    public static final double TOWER_R = 119;
    public static final double TOWER_SIZE = 4.5;
    public static final int TOWER_TOP = 86;
    public static final double GATE_TOWER_X = 7.5;
    public static final int GATE_TOP = 73;

    /** The Bell, cracked, lying on the Kneeling Ring due south with its mouth to the bore: axis height, mouth, crown. */
    public static final int BELL_AXIS = DECK + 5;
    public static final double BELL_MOUTH = 41;
    public static final double BELL_LENGTH = 9;

    // ---- geometry ---------------------------------------------------------------------------------------------------

    public static double radius(double x, double z) {
        return Math.sqrt(x * x + z * z);
    }

    /** Compass bearing in degrees clockwise from north (-z), in [0, 360). */
    public static double bearing(double x, double z) {
        double b = Math.toDegrees(Math.atan2(x, -z));
        return b < 0 ? b + 360 : b;
    }

    /** Distance across a line out from the axis on bearing b0 (signed, east of a north line positive); NaN behind it. */
    public static double across(double x, double z, double b0) {
        double a = Math.toRadians(b0);
        double along = x * Math.sin(a) - z * Math.cos(a);
        return along <= 0 ? Double.NaN : x * Math.cos(a) + z * Math.sin(a);
    }

    /** True within half blocks of the line out on bearing b0. */
    public static boolean onLine(double x, double z, double b0, double half) {
        double t = across(x, z, b0);
        return !Double.isNaN(t) && Math.abs(t) <= half;
    }

    /** The point r out on bearing b, rounded to a block. */
    public static int[] at(double r, double b) {
        double a = Math.toRadians(b);
        return new int[] {(int) Math.round(r * Math.sin(a)), (int) Math.round(-r * Math.cos(a))};
    }

    /** Which street a point is on (0 to SPOKES - 1), or -1. */
    public static int spoke(double x, double z) {
        for (int s = 0; s < SPOKES; s++) {
            if (onLine(x, z, s * 360.0 / SPOKES, SPOKE_HALF)) {
                return s;
            }
        }
        return -1;
    }

    /** True on a bridge's deck or parapet (half + 1 either side). */
    public static boolean onBridge(double x, double z, double half) {
        for (int b : BRIDGES) {
            if (onLine(x, z, b, half)) {
                return true;
            }
        }
        return false;
    }

    /** Which ring of the Vigil a radius lies in: 0 the Kneeling Ring, 1 to 4 the terraces; -1 inside, 5 the wall on. */
    public static int ring(double r) {
        if (r < RINGS[0]) {
            return -1;
        }
        for (int i = 0; i < TOPS.length; i++) {
            if (r < RINGS[i + 1]) {
                return i;
            }
        }
        return TOPS.length;
    }

    /**
     * The rifling's ledge: the walking heights it passes at bearing b, highest first. It is one helix, rising
     * clockwise PITCH a turn, that reaches the crown at bearing LANDING; past that the crown's landing runs level to
     * north, over the turn below.
     */
    public static double[] ledgeWalks(double b) {
        double behind = LANDING - b;
        if (behind <= 0) {
            behind += 360;
        }
        double top = CROWN_WALK - behind / 360 * PITCH;
        boolean landing = b >= LANDING;
        int turns = top < LEDGE_BOTTOM ? 0 : (int) Math.floor((top - LEDGE_BOTTOM) / PITCH) + 1;
        double[] out = new double[turns + (landing ? 1 : 0)];
        int i = 0;
        if (landing) {
            out[i++] = CROWN_WALK;
        }
        for (int k = 0; k < turns; k++) {
            out[i++] = top - k * PITCH;
        }
        return out;
    }

    /** The outer stair's walking height at bearing b: DECK + 1 at north, one turn clockwise up to the crown. */
    public static double stairWalk(double b) {
        double rise = CROWN_WALK - (DECK + 1);
        return Math.min(CROWN_WALK, DECK + 1 + b / LANDING * rise);
    }

    /** A walking height rounded down to a half block: whole for a full block's top, .5 for a bottom slab's. */
    public static double halfStep(double walk) {
        return Math.floor(walk * 2) / 2;
    }

    /** The Bell's outer radius at u blocks from its mouth along its axis (a flared lip, a waist, a rounded crown). */
    public static double bellRadius(double u) {
        if (u < 0 || u > BELL_LENGTH) {
            return 0;
        }
        if (u < 1.5) {
            return 4.6 - 0.4 * u;
        }
        if (u < 7.5) {
            return 4.0 - 0.12 * (u - 1.5);
        }
        return 3.3 - 1.1 * (u - 7.5);
    }
}
