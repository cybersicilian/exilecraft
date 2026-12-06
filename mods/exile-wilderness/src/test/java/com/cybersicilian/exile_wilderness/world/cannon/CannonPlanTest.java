package com.cybersicilian.exile_wilderness.world.cannon;

import static com.cybersicilian.exile_wilderness.world.cannon.CannonPlan.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The Stellar Cannon's plan stands where the world allows it, and both of its climbs can be walked. */
class CannonPlanTest {
    private static final Path DATA = Path.of("src/main/resources/data/exile_wilderness");

    private static JsonObject json(String path) throws IOException {
        return JsonParser.parseString(Files.readString(DATA.resolve(path))).getAsJsonObject();
    }

    @Test
    void everyPieceIsWithinTheStructuresReach() {
        int sx = CENTRE_X >> 4;
        int sz = CENTRE_Z >> 4;
        int edge = (int) Math.ceil(EDGE);
        for (int cx = (CENTRE_X - edge) >> 4; cx <= (CENTRE_X + edge) >> 4; cx++) {
            for (int cz = (CENTRE_Z - edge) >> 4; cz <= (CENTRE_Z + edge) >> 4; cz++) {
                double x = Math.clamp(CENTRE_X, (cx << 4) + 0.5, (cx << 4) + 15.5) - CENTRE_X;
                double z = Math.clamp(CENTRE_Z, (cz << 4) + 0.5, (cz << 4) + 15.5) - CENTRE_Z;
                if (radius(x, z) <= EDGE) {
                    assertTrue(Math.abs(cx - sx) <= 8 && Math.abs(cz - sz) <= 8,
                            "chunk " + cx + "," + cz + " is more than 8 chunks from the start, so it would never be drawn");
                }
            }
        }
    }

    @Test
    void itStandsInTheBoundarySeasShortOfThePole() throws IOException {
        JsonObject sea = json("rings/overworld.json").getAsJsonObject("boundary_sea");
        double pole = Math.PI * sea.get("sphere_radius").getAsDouble();
        double land = pole - sea.get("width").getAsDouble();
        assertEquals(0, CENTRE_X, "due south of the Foundry, on the prime meridian");
        assertTrue(CENTRE_Z + EDGE <= pole - 16, "the city's south edge must stay clear of the pole, where SeaWrap carries ships over");
        assertTrue(CENTRE_Z - EDGE >= land - 64, "the city stands in the Boundary Seas, not on the land's shore");
    }

    @Test
    void thePlacementPutsItWhereThePlanIs() throws IOException {
        JsonObject placement = json("worldgen/structure_set/stellar_cannon.json").getAsJsonObject("placement");
        assertEquals(CENTRE_Z, placement.get("inner_radius").getAsInt());
        assertEquals(CENTRE_Z, placement.get("outer_radius").getAsInt());
        assertEquals(180, placement.get("bearing").getAsInt());
        assertEquals(1, placement.get("count").getAsInt());
    }

    @Test
    void theLedgeClimbsInHalfSteps() {
        for (int x = -15; x <= 15; x++) {
            for (int z = -15; z <= 15; z++) {
                if (!walkable(x, z, LEDGE_IN + 1, BORE)) {
                    continue;
                }
                for (int[] d : new int[][] {{1, 0}, {0, 1}}) {
                    if (walkable(x + d[0], z + d[1], LEDGE_IN + 1, BORE)) {
                        joined(helix(x, z), helix(x + d[0], z + d[1]), x, z);
                    }
                }
            }
        }
        double[] top = ledgeWalks(LANDING - 0.01);
        assertTrue(Math.abs(top[0] - CROWN_WALK) < 0.01, "the ledge's top turn reaches the crown at its landing");
        double[] any = ledgeWalks(90);
        assertTrue(any[any.length - 1] - PITCH < LEDGE_BOTTOM, "the ledge runs down to the pool");
    }

    @Test
    void theOuterStairClimbsInHalfSteps() {
        for (int x = -27; x <= 27; x++) {
            for (int z = -27; z <= 27; z++) {
                for (int[] d : new int[][] {{1, 0}, {0, 1}}) {
                    int x2 = x + d[0];
                    int z2 = z + d[1];
                    if (!walkable(x, z, BARREL, STAIR_OUT - 1) || !walkable(x2, z2, BARREL, STAIR_OUT - 1)) {
                        continue;
                    }
                    double b1 = bearing(x, z);
                    double b2 = bearing(x2, z2);
                    if (Math.abs(b1 - b2) > 180) {
                        continue; // across north: the stair's foot and its landing are a turn apart, with a rail between
                    }
                    double step = Math.abs(halfStep(stairWalk(b1)) - halfStep(stairWalk(b2)));
                    assertTrue(step <= 0.5, "the stair steps " + step + " at " + x + "," + z);
                }
            }
        }
        assertEquals(DECK + 1, stairWalk(0), 1e-9);
        assertEquals(CROWN_WALK, stairWalk(LANDING), 1e-9);
    }

    @Test
    void theChargersStandOnTheCrownClearOfItsRails() {
        for (int bearing : CHARGERS) {
            int[] p = at(CHARGER_R, bearing);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    double r = radius(p[0] + dx, p[1] + dz);
                    assertTrue(r >= BORE + 1 && r < BARREL - 1, "charger at " + bearing + " overhangs the crown's rail: r " + r);
                }
            }
        }
    }

    @Test
    void theRingsStepDownToTheSea() {
        assertEquals(TOPS.length + 1, RINGS.length);
        for (int i = 1; i < TOPS.length; i++) {
            assertEquals(TOPS[i - 1] - STAIR_RUN / 2, TOPS[i], "a street's stair of " + STAIR_RUN + " half steps spans each drop");
            assertTrue(RINGS[i + 1] - RINGS[i] >= PROMENADE + STAIR_RUN, "ring " + i + " holds its promenade and stair");
        }
        assertTrue(TOPS[TOPS.length - 1] > WATER + 2, "the lowest terrace stands clear of the sea");
        assertTrue(BELL_MOUTH >= MOAT + 1 && bellRadius(0.5) <= 5, "the Bell lies on the Kneeling Ring");
    }

    private static boolean walkable(int x, int z, double in, double out) {
        double r = radius(x, z);
        return r >= in && r < out;
    }

    /** A column's ledge heights without the crown's landing. */
    private static double[] helix(int x, int z) {
        double b = bearing(x, z);
        double[] all = ledgeWalks(b);
        if (b < LANDING) {
            return all;
        }
        double[] out = new double[all.length - 1];
        System.arraycopy(all, 1, out, 0, out.length);
        return out;
    }

    /** Every walk of a, away from the ledge's two ends, has a walk of b within half a block. */
    private static void joined(double[] a, double[] b, int x, int z) {
        for (double wa : a) {
            if (wa < LEDGE_BOTTOM + 1 || wa > CROWN_WALK - 1) {
                continue;
            }
            double best = Double.MAX_VALUE;
            for (double wb : b) {
                best = Math.min(best, Math.abs(halfStep(wa) - halfStep(wb)));
            }
            assertTrue(best <= 0.5, "the ledge steps " + best + " at " + x + "," + z + " (walk " + wa + ")");
        }
    }
}
