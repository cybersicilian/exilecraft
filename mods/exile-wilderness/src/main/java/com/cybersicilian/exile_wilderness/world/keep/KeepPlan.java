package com.cybersicilian.exile_wilderness.world.keep;

import com.cybersicilian.exile_wilderness.world.noise.HollowShape.Rect;

/**
 * Where everything in Kaplan's Keep stands (docs/bosses/23-kaplan.md, "The keep"). Coordinates are blocks from the
 * keep's origin, the Core's centre: x east, z south, y absolute. The keep faces south, the Rising's way; walk level is
 * y 0 on the plinth the Core's terrain raises for it ({@code worldgen/noise_settings/core.json}, the hollow's plinth,
 * which {@code KeepPlanTest} holds to {@link #PLINTH} and {@link #PIT}).
 *
 * <p>From the south: the Causeway over the lava, the Forecourt with the two colossi, the curtain wall and gatehouse,
 * the Bailey, the inner wall and Pit Gate, the Pit Hall with the Great Span across the Pit, the throne dais, and the
 * donjon. The fight (Exile Frontier) reads the Span's bays and piers from here.
 */
public final class KeepPlan {
    private KeepPlan() {
    }

    /** The plinth's top course; the keep's floors are laid in it and it is walked on at y 0. */
    public static final int FLOOR = -1;
    /** The cavern's bed under the lava sea (the Core's sea level is -40, so lava stands to y -41). */
    public static final int BED = -56;
    public static final int LAVA_TOP = -41;

    /** The rock the keep stands on, and the well through it that is the Pit. */
    public static final Rect PLINTH = new Rect(-66, 66, -122, 70);
    public static final Rect PIT = new Rect(-24, 24, -71, -5);

    // ---- the approach -------------------------------------------------------------------------------------------

    /** The Causeway: an arched bridge from the cavern wall to the Forecourt. */
    public static final int CAUSEWAY_HALF = 5;
    public static final int CAUSEWAY_NORTH = 71;
    public static final int CAUSEWAY_SOUTH = 143;
    /** Its arches' piers stand every this many blocks from the Forecourt, each 3 deep. */
    public static final int ARCH = 18;
    /** The mouth carved into the cavern wall at its far end. */
    public static final int MOUTH = 130;
    /**
     * The Causeway's spits (#1944): vents in the lava sea beside it, each {x, z}, three blocks out from the parapets
     * and alternating sides, between the Forecourt and the mouth. Never on the fight floor.
     */
    public static final int[][] SPITS = {{8, 80}, {-8, 96}, {8, 112}, {-8, 128}};

    /** The Forecourt between the curtain and the Causeway, and the two colossi on it (their pedestal centres). */
    public static final Rect FORECOURT = new Rect(-40, 40, 51, 70);
    public static final int COLOSSUS_X = 19;
    public static final int COLOSSUS_Z = 61;

    // ---- the outer ward -----------------------------------------------------------------------------------------

    /** The curtain wall on the south face, the gate through it, and its two gate towers. */
    public static final Rect CURTAIN = new Rect(-52, 52, 40, 50);
    public static final int CURTAIN_TOP = 36;
    public static final int GATE_HALF = 5;
    public static final int GATE_TOP = 14;
    public static final int GATE_TOWER_X = 12;
    public static final int GATE_TOWER_Z = 45;
    public static final int GATE_TOWER_R = 6;
    public static final int GATE_TOWER_TOP = 48;
    /** The side curtains of the Bailey, and the four corner towers. */
    public static final int SIDE_WALL_IN = 47;
    public static final int SIDE_WALL_OUT = 52;
    public static final int CORNER_X = 52;
    public static final int[] CORNER_Z = {45, 4};
    public static final int CORNER_R = 7;
    public static final int CORNER_TOP = 60;
    /** The Bailey: the colliers' yard, between the curtain and the inner wall. */
    public static final Rect BAILEY = new Rect(-46, 46, 9, 39);

    // ---- the inner ward -----------------------------------------------------------------------------------------

    /** The inner wall and the Pit Gate through it. */
    public static final Rect INNER_WALL = new Rect(-52, 52, 0, 8);
    public static final int INNER_TOP = 44;
    public static final int PIT_GATE_HALF = 5;
    public static final int PIT_GATE_TOP = 15;
    /** The Pit Hall's side walls stand on the plinth either side of the Pit, open to the cavern above. */
    public static final int HALL_WALL_IN = 25;
    public static final int HALL_WALL_OUT = 29;
    public static final int HALL_TOP = 56;
    /** The landing inside the Pit Gate, south of the Pit. */
    public static final Rect LANDING = new Rect(-24, 24, -4, -1);

    /** The Great Span: five timber bays carried on four stone piers across the Pit, 31 wide (Kaplan stands 38). */
    public static final int SPAN_HALF = 15;
    public static final int BAYS = 5;
    public static final int BAY = 11;
    public static final int PIER = 3;
    /** The timber bearers under each bay run north-south at these x. */
    public static final int[] BEARERS = {-12, -8, -4, 0, 4, 8, 12};

    /** The south (largest) z of bay i, 0 the nearest the gate. */
    public static int baySouth(int i) {
        return PIT.maxZ() - i * (BAY + PIER);
    }

    /** The north (smallest) z of bay i. */
    public static int bayNorth(int i) {
        return baySouth(i) - BAY + 1;
    }

    /** Whether z falls on pier i's three rows (pier i stands north of bay i, i from 0 to BAYS - 2). */
    public static int pierAt(int z) {
        for (int i = 0; i < BAYS - 1; i++) {
            if (z < bayNorth(i) && z >= bayNorth(i) - PIER) {
                return i;
            }
        }
        return -1;
    }

    /** The bay whose deck holds z, or -1. */
    public static int bayAt(int z) {
        for (int i = 0; i < BAYS; i++) {
            if (z <= baySouth(i) && z >= bayNorth(i)) {
                return i;
            }
        }
        return -1;
    }

    /** The throne dais north of the Pit, and the throne on it (seat nine blocks high: Kaplan has outgrown it). */
    public static final Rect DAIS = new Rect(-24, 24, -92, -72);
    public static final int THRONE_Z = -84;
    public static final int THRONE_BACK_TOP = 30;
    /** The donjon behind the throne, its wall thickness, and its corner turrets. */
    public static final Rect DONJON = new Rect(-30, 30, -114, -93);
    public static final int DONJON_WALL = 3;
    public static final int DONJON_TOP = 84;
    public static final int TURRET_R = 4;
    public static final int TURRET_TOP = 94;
    /**
     * The postern through the donjon's south face onto the dais, east of the throne and its steps: 3 wide, 4 high, at
     * x {@code POSTERN_X} +-1. Peggers come through it from phase 3 (#1942, #1944).
     */
    public static final int POSTERN_X = 20;
    public static final int POSTERN_TOP = 3;
    /** The lectern inside the postern holding Einhar's tally, continued (#1944), and the book's id. */
    public static final int TALLY_Z = -99;
    public static final String TALLY_BOOK = "exile_core:einhar_tally_continued";

    /** Lava falls from niches in the hall walls into the Pit's side gaps, clear of the timber. */
    public static final int[] LAVAFALL_Z = {-26, -50};
    public static final int LAVAFALL_Y = 46;
    /** Fire cages hung on chains from the cavern roof over the Pit's side gaps, at Kaplan's hood. */
    public static final int CAGE_X = 20;
    public static final int[] CAGE_Z = {-12, -40, -64};
    public static final int CAGE_Y = 34;

    /** Every column the keep builds in, for its pieces: the plinth and the Causeway's far end. */
    public static final Rect EXTENT = new Rect(PLINTH.minX(), PLINTH.maxX(), PLINTH.minZ(), CAUSEWAY_SOUTH);
    /** The keep's pieces reach from the cavern's bed to above the turrets. */
    public static final int BOTTOM = BED - 2;
    public static final int TOP = 120;
}
