package com.cybersicilian.exile_wilderness.world.globe;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * The ball turned in noise space (#1673): a turn is an isometry, so every field read on a turned ball is as uniform
 * as on the unturned one; the Foundry's pole lands where the ball points it; an unturned ball is the map's own; and the
 * orientation's search covers the sphere and scores each ring's share of sea inside the shore band.
 */
class BallTest {
    private static final double R = 10019 / Math.PI;
    private static final int[] RINGS = {1200, 3000, 5400, 7800, 10000};

    @Test
    void aTurnKeepsLengthsAndAngles() {
        Random random = new Random(1673);
        for (double[] d : SphereField.evenDirections(40)) {
            Ball ball = Ball.of(R).pointing(d[0], d[1], d[2]);
            for (int i = 0; i < 50; i++) {
                double[] a = {random.nextGaussian(), random.nextGaussian(), random.nextGaussian()};
                double[] b = {random.nextGaussian(), random.nextGaussian(), random.nextGaussian()};
                double[] ta = ball.turn(a);
                double[] tb = ball.turn(b);
                assertEquals(dot(a, a), dot(ta, ta), 1e-9, "lengths kept");
                assertEquals(dot(a, b), dot(ta, tb), 1e-9, "angles kept");
                assertEquals(det(a, b, cross(a, b)), det(ta, tb, cross(ta, tb)), 1e-9, "a turn, not a mirror");
            }
        }
    }

    @Test
    void theFoundryReadsWhereTheBallPoints() {
        for (double[] d : SphereField.evenDirections(40)) {
            Ball ball = Ball.of(R).pointing(d[0] * 3, d[1] * 3, d[2] * 3); // any length: the pole is a direction
            assertArrayEquals(new double[] {R * d[0], R * d[1], R * d[2]}, ball.point(0, 0), 1e-9);
        }
        Ball reversed = Ball.of(R).pointing(0, -1, 0);
        assertArrayEquals(new double[] {0, -R, 0}, reversed.point(0, 0), 1e-9);
        double[] p = SphereField.point(1234, -567, R);
        assertEquals(dot(p, p), dot(reversed.point(1234, -567), reversed.point(1234, -567)), 1e-6);
    }

    @Test
    void anUnturnedBallIsTheMapsOwn() {
        Ball ball = Ball.of(R);
        assertTrue(ball.unturned());
        for (double x = -9000; x <= 9000; x += 1500) {
            for (double z = -9000; z <= 9000; z += 1500) {
                assertArrayEquals(SphereField.point(x, z, R), ball.point(x, z), 0);
            }
        }
    }

    @Test
    void aTurnedBallStillReadsOneValuePerSpherePoint() {
        Ball ball = Ball.of(R).pointing(0.3, -0.5, 0.8);
        double pole = GlobeMap.poleDistance(R);
        Random random = new Random(1614);
        for (int i = 0; i < 200; i++) {
            double past = random.nextDouble() * 0.2 * pole;
            double bearing = random.nextDouble() * 2 * Math.PI;
            double x = (pole + past) * Math.sin(bearing);
            double z = (pole + past) * Math.cos(bearing);
            double[] in = GlobeMap.overPole(x, z, pole);
            assertArrayEquals(ball.point(in[0], in[1]), ball.point(x, z), 1e-6);
        }
        double[] rim = ball.point(0, pole);
        for (double bearing = 0.1; bearing < 2 * Math.PI; bearing += 0.7) {
            assertArrayEquals(rim, ball.point(pole * Math.sin(bearing), pole * Math.cos(bearing)), 1e-6);
        }
    }

    @Test
    void ringBandsStopAtTheShore() {
        assertArrayEquals(new double[] {0, 1200, 3000, 5400, 7800, 9251}, BallOrientation.bands(RINGS, 9251), 0);
        assertArrayEquals(new double[] {0, 1200, 2000}, BallOrientation.bands(RINGS, 2000), 0);
        assertArrayEquals(new double[] {0}, BallOrientation.bands(new int[0], 9251), 0);
    }

    @Test
    void bandSamplesStayInTheirBandAndCountTheirArea() {
        double from = 3000;
        double to = 5400;
        double mid = 4200;
        double[][] ball = SphereField.evenOnBall(from, to, R, 4000);
        assertTrue(Arrays.stream(ball).allMatch(c -> within(c, from, to)));
        double inner = (Math.cos(from / R) - Math.cos(mid / R)) / (Math.cos(from / R) - Math.cos(to / R));
        assertEquals(inner, Arrays.stream(ball).filter(c -> Math.hypot(c[0], c[1]) < mid).count() / 4000.0, 0.002);
        double[][] map = SphereField.evenOnMap(from, to, 4000);
        assertTrue(Arrays.stream(map).allMatch(c -> within(c, from, to)));
        double flat = (mid * mid - from * from) / (to * to - from * from);
        assertEquals(flat, Arrays.stream(map).filter(c -> Math.hypot(c[0], c[1]) < mid).count() / 4000.0, 0.002);
        assertArrayEquals(SphereField.evenOnBall(9251, R, 100)[37], SphereField.evenOnBall(0, 9251, R, 100)[37], 1e-9);
    }

    @Test
    void theSearchCoversTheSphere() {
        double[][] dirs = SphereField.evenDirections(BallOrientation.CANDIDATES);
        assertArrayEquals(new double[] {0, 1, 0}, dirs[0], 0, "the unturned ball is tried first");
        double worst = 0;
        Random random = new Random(7);
        for (int i = 0; i < 4000; i++) { // every direction lies near a candidate
            double[] v = {random.nextGaussian(), random.nextGaussian(), random.nextGaussian()};
            double n = Math.sqrt(dot(v, v));
            double best = Double.MAX_VALUE;
            for (double[] d : dirs) {
                best = Math.min(best, Math.acos(Math.min(1, dot(v, d) / n)));
            }
            worst = Math.max(worst, best);
        }
        assertTrue(worst < Math.toRadians(25), "64 poles leave no gap wider than 25 degrees: " + Math.toDegrees(worst));
    }

    @Test
    void theScoreIsTheSquaredDistanceOfTheRingsShares() {
        assertEquals(0, BallOrientation.score(new double[] {0.46, 0.63}, new double[] {0.46, 0.63}), 0);
        assertEquals(0.52 * 0.52 + 0.01 * 0.01,
                BallOrientation.score(new double[] {0.98, 0.62}, new double[] {0.46, 0.63}), 1e-12);
    }

    private static boolean within(double[] c, double from, double to) {
        double r = Math.hypot(c[0], c[1]);
        return r >= from - 1e-6 && r <= to + 1e-6;
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static double[] cross(double[] a, double[] b) {
        return new double[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static double det(double[] a, double[] b, double[] c) {
        return dot(a, cross(b, c));
    }
}
