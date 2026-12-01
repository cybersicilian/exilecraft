package com.cybersicilian.exile_wilderness.world.globe;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Random;
import org.junit.jupiter.api.Test;

/** The sphere map's far side (docs/globe.md, #1575): its own inverse, the poles and the half turn. */
class GlobeMapTest {
    private static final double R = 625;

    @Test
    void theFarSideOfTheFarSideIsHome() {
        Random random = new Random(1575);
        for (int i = 0; i < 1000; i++) {
            double r = 1 + random.nextDouble() * (R - 2);
            double bearing = random.nextDouble() * 2 * Math.PI;
            double x = r * Math.sin(bearing);
            double z = r * Math.cos(bearing);
            double[] far = GlobeMap.antipode(x, z, R);
            assertArrayEquals(new double[] {x, z}, GlobeMap.antipode(far[0], far[1], R), 1e-6);
            // Opposite bearing, R - r out: so the two always lie R apart, on a line through the centre.
            assertEquals(R - r, Math.hypot(far[0], far[1]), 1e-6);
            assertEquals(R, Math.hypot(far[0] - x, far[1] - z), 1e-6);
        }
    }

    @Test
    void theNorthPoleGoesToTheRisingDueSouth() {
        assertArrayEquals(new double[] {0, R}, GlobeMap.antipode(0, 0, R), 1e-9);
        assertArrayEquals(new double[] {0, R}, GlobeMap.antipode(0.2, -0.1, R), 1e-9);
    }

    @Test
    void nearTheRimComesOutNearTheCentre() {
        double[] far = GlobeMap.antipode(R - 10, 0, R);
        assertArrayEquals(new double[] {-10, 0}, far, 1e-9);
    }

    @Test
    void theOverworldSphereHasItsPoleAtPiTimesItsRadius() {
        assertEquals(10018.5, GlobeMap.poleDistance(3189), 0.1, "Ian's sphere of 3,189: the south pole 10,019 out");
        assertEquals(20037, 2 * GlobeMap.poleDistance(3189), 1, "a great circle");
    }

    @Test
    void overThePoleComesBackOnTheOppositeBearing() {
        double pole = 10019;
        assertArrayEquals(new double[] {-10015, 0}, GlobeMap.overPole(10023, 0, pole), 1e-9, "4 past due east is 4 short due west");
        assertArrayEquals(new double[] {0, -10018}, GlobeMap.overPole(0, 10020, pole), 1e-9);
        double d = 10021 / Math.sqrt(2);
        double[] diag = GlobeMap.overPole(d, -d, pole);
        assertEquals(10017, Math.hypot(diag[0], diag[1]), 1e-9);
        assertEquals(-1, Math.signum(diag[0]));
        assertEquals(1, Math.signum(diag[1]), 0, "north-east goes to south-west");
        assertArrayEquals(new double[] {5000, -3}, GlobeMap.overPole(5000, -3, pole), 1e-9, "inside the rim stays put");
        assertArrayEquals(new double[] {0, 0}, GlobeMap.overPole(30000, 0, pole), 1e-9, "a whole pole past lands home");
        Random random = new Random(3189);
        for (int i = 0; i < 1000; i++) {
            double past = random.nextDouble() * 200;
            double bearing = random.nextDouble() * 2 * Math.PI;
            double[] to = GlobeMap.overPole((pole + past) * Math.sin(bearing), (pole + past) * Math.cos(bearing), pole);
            assertEquals(pole - past, Math.hypot(to[0], to[1]), 1e-6, "as far short as it went past");
        }
    }

    @Test
    void theHalfTurnSwapsNorthAndSouthAndKeepsEastAndWest() {
        assertEquals(180f, GlobeMap.flipYaw(0f));   // facing south comes up facing north
        assertEquals(90f, GlobeMap.flipYaw(90f));   // facing west stays west
        assertEquals(-90f, GlobeMap.flipYaw(270f));  // facing east stays east (-90 is 270)
        assertEquals(37f, GlobeMap.flipYaw(GlobeMap.flipYaw(37f)), 1e-4f);
    }
}
