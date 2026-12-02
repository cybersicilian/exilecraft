package com.cybersicilian.exile_wilderness.world.globe;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

/** The sphere map's far side (docs/globe.md, #1575), and the primitives generators measure the ball with (#1613). */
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

    private static final double BALL = 3189;

    @Test
    void aMapPositionComesBackFromTheBall() {
        Random random = new Random(1613);
        for (int i = 0; i < 1000; i++) {
            double r = random.nextDouble() * (GlobeMap.poleDistance(BALL) - 1);
            double bearing = random.nextDouble() * 2 * Math.PI;
            double x = r * Math.sin(bearing);
            double z = r * Math.cos(bearing);
            double[] s = GlobeMap.toSphere(x, z, BALL);
            assertEquals(BALL, Math.sqrt(s[0] * s[0] + s[1] * s[1] + s[2] * s[2]), 1e-6, "on the ball");
            assertArrayEquals(new double[] {x, z}, GlobeMap.fromSphere(s[0], s[1], s[2], BALL), 1e-5);
        }
        assertArrayEquals(new double[] {0, GlobeMap.poleDistance(BALL)}, GlobeMap.fromSphere(0, -1, 0, BALL), 1e-9,
                "the south pole maps due south");
    }

    @Test
    void theArcFromTheFoundryIsTheMapDistance() {
        Random random = new Random(3189);
        for (int i = 0; i < 1000; i++) {
            double r = random.nextDouble() * GlobeMap.poleDistance(BALL);
            double bearing = random.nextDouble() * 2 * Math.PI;
            assertEquals(r, GlobeMap.arc(0, 0, r * Math.sin(bearing), r * Math.cos(bearing), BALL), 1e-6);
        }
    }

    @Test
    void antipodesLieHalfAGreatCircleApart() {
        double pole = GlobeMap.poleDistance(BALL);
        Random random = new Random(1612);
        for (int i = 0; i < 1000; i++) {
            double r = 1 + random.nextDouble() * (pole - 2);
            double bearing = random.nextDouble() * 2 * Math.PI;
            double x = r * Math.sin(bearing);
            double z = r * Math.cos(bearing);
            double[] far = GlobeMap.antipode(x, z, pole);
            assertEquals(pole, GlobeMap.arc(x, z, far[0], far[1], BALL), 1e-4);
        }
    }

    @Test
    void theRimRunsShortAndTheEquatorHoldsTwoOverPi() {
        double equator = GlobeMap.poleDistance(BALL) / 2;
        assertEquals(1, GlobeMap.areaScale(0, BALL), 1e-12);
        assertEquals(2 / Math.PI, GlobeMap.areaScale(equator, BALL), 1e-12);
        assertEquals(0, GlobeMap.areaScale(GlobeMap.poleDistance(BALL), BALL), 1e-9);
        // A step toward the centre is true; one along the rim shrinks; both agree with the arc for short steps.
        assertEquals(10, GlobeMap.stepLen(equator, 0, -10, 0, BALL), 1e-12);
        assertEquals(10 * 2 / Math.PI, GlobeMap.stepLen(equator, 0, 0, 10, BALL), 1e-12);
        Random random = new Random(625);
        for (int i = 0; i < 200; i++) {
            double x = (random.nextDouble() - 0.5) * 18000;
            double z = (random.nextDouble() - 0.5) * 18000;
            double dx = random.nextDouble() * 4 - 2;
            double dz = random.nextDouble() * 4 - 2;
            if (Math.hypot(x, z) < GlobeMap.poleDistance(BALL) - 50) {
                assertEquals(GlobeMap.arc(x, z, x + dx, z + dz, BALL), GlobeMap.stepLen(x, z, dx, dz, BALL), 1e-2);
            }
        }
        double d = 700;
        assertEquals(GlobeMap.chord2For(d, BALL), GlobeMap.chord2(GlobeMap.toSphere(0, 0, BALL), GlobeMap.toSphere(d, 0, BALL)), 1e-6);
        assertTrue(GlobeMap.chord2For(d + 1, BALL) > GlobeMap.chord2For(d, BALL), "chords grow with the arc");
    }

    /**
     * #1614's done check, its geometry: a chunk at r 9,000 and the one 16 blocks round the parallel on the ball, about
     * 144 blocks (9x) round on the map. The fields read at toSphere, which lies on the ball and matches the globe
     * tool's sphere.js (the same formula; a point checked by hand from node is pinned here).
     */
    @Test
    void nineThousandOutTheNeighbourRoundTheParallelIsNineTimesFurtherOnTheMap() {
        double r = 9000;
        double turn = 16 / (BALL * Math.sin(r / BALL));
        double[] b = {r * Math.sin(turn), r * Math.cos(turn)};
        assertEquals(16, GlobeMap.arc(0, r, b[0], b[1], BALL), 1e-3, "one chunk apart on the ball");
        assertEquals(8.99, r * turn / 16, 0.01, "nine chunks apart on the map");
        assertEquals(1 / GlobeMap.areaScale(r, BALL), r * turn / 16, 1e-9);
        double[] p = GlobeMap.toSphere(b[0], b[1], BALL);
        assertEquals(BALL, Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]), 1e-9, "on the ball");
        double k = GlobeMap.areaScale(r, BALL);
        assertArrayEquals(new double[] {b[0] * k, GlobeMap.sphereY(r, BALL), b[1] * k}, p, 1e-9);
        assertArrayEquals(SPHERE_JS_AT_0_9000, GlobeMap.toSphere(0, 9000, BALL), 1e-9, "sphere.js toSphere(0, 9000)");
    }

    /** node: toSphere(0, 9000) from tools/globe/js/sphere.js. */
    private static final double[] SPHERE_JS_AT_0_9000 = {0, -3027.721769906716, 1001.3100838566164};
}
