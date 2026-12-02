package com.cybersicilian.exile_wilderness.world.globe;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Fields read on the ball (#1614, #1618): isotropic on the sphere whatever the map's stretch, one value per sphere
 * point, and vanilla's warp turned onto three axes. The noise is a stand-in: plane waves of one wavelength in random
 * directions, whose correlation at true distance d is sin(kd)/(kd) in every direction.
 */
class SphereFieldTest {
    private static final double OVERWORLD = 10019 / Math.PI;
    private static final double UNDERGARDEN = OVERWORLD / 4;
    private static final double WAVELENGTH = 200;

    @Test
    void theFieldIsAsCloseAlongTheRimAsOutFromTheCentre() {
        for (double radius : new double[] {OVERWORLD, UNDERGARDEN}) {
            double r = 9000 / 10019.0 * Math.PI * radius; // 9,000 out on the overworld: the map stretches the rim 9x
            for (double lag : new double[] {20, 40, 80}) {
                double along = correlation(radius, r, lag, true, true);
                double out = correlation(radius, r, lag, false, true);
                double expected = sinc(2 * Math.PI / WAVELENGTH * lag);
                assertEquals(out, along, 0.06, "R " + radius + ", lag " + lag + ": along the rim as out from the centre");
                assertEquals(expected, along, 0.06, "R " + radius + ", lag " + lag + ": the stand-in's own correlation");
            }
        }
    }

    @Test
    void onTheFlatMapTheRimWouldNotMatch() {
        // The control: the same steps read on the map, as before #1614, decorrelate along the rim nine times too fast.
        double along = correlation(OVERWORLD, 9000, 40, true, false);
        double out = correlation(OVERWORLD, 9000, 40, false, false);
        assertTrue(out - along > 0.4, "flat map: out " + out + ", along " + along);
    }

    @Test
    void mapPointsOfOneSpherePointReadOneValue() {
        for (double radius : new double[] {OVERWORLD, UNDERGARDEN, OVERWORLD / 8, OVERWORLD / 16}) {
            SphereField.Noise3 noise = waves(radius > 1000 ? 7 : 8, radius / 3, 96);
            double pole = GlobeMap.poleDistance(radius);
            // The rim is the south pole, a single point: every bearing reads the same.
            double rim = read(noise, 0, pole, radius);
            for (double bearing = 0.1; bearing < 2 * Math.PI; bearing += 0.7) {
                assertEquals(rim, read(noise, pole * Math.sin(bearing), pole * Math.cos(bearing), radius), 1e-6);
            }
            // Past the rim is the column as far short of it on the opposite bearing.
            Random random = new Random(1614);
            for (int i = 0; i < 200; i++) {
                double past = random.nextDouble() * 0.2 * pole;
                double bearing = random.nextDouble() * 2 * Math.PI;
                double x = (pole + past) * Math.sin(bearing);
                double z = (pole + past) * Math.cos(bearing);
                double[] in = GlobeMap.overPole(x, z, pole);
                assertEquals(read(noise, in[0], in[1], radius), read(noise, x, z, radius), 1e-9);
                assertEquals(radius, norm(SphereField.point(x, z, radius)), 1e-6, "past the rim still on the ball");
            }
        }
    }

    @Test
    void everyColumnStandsOnTheBall() {
        Random random = new Random(3189);
        for (int i = 0; i < 1000; i++) {
            double x = (random.nextDouble() * 2 - 1) * 10019;
            double z = (random.nextDouble() * 2 - 1) * 10019;
            double[] p = SphereField.point(x, z, OVERWORLD);
            assertEquals(OVERWORLD, norm(p), 1e-6);
            if (Math.hypot(x, z) < 10019) {
                assertArrayEquals(GlobeMap.toSphere(x, z, OVERWORLD), p, 1e-12);
            }
        }
        assertArrayEquals(new double[] {0, OVERWORLD, 0}, SphereField.point(0, 0, OVERWORLD), 1e-9, "the Foundry: north pole");
    }

    @Test
    void theWarpTurnsVanillasAxes() {
        SphereField.Noise3 tag = (x, y, z) -> x + 10 * y + 100 * z;
        double[] p = {4, 8, 12}; // a quarter of it: (1, 2, 3)
        assertEquals(4 * (1 + 20 + 300), SphereField.shift(tag, p, SphereField.SHIFT_X), 1e-12, "shift_a: (x, y, z)");
        assertEquals(4 * (3 + 10 + 200), SphereField.shift(tag, p, SphereField.SHIFT_Z), 1e-12, "shift_b: (z, x, y)");
        assertEquals(4 * (2 + 30 + 100), SphereField.shift(tag, p, SphereField.SHIFT_Y), 1e-12, "the ball's third: (y, z, x)");
    }

    @Test
    void oneRuleForEveryNoiseAndTheWarpRunsAcrossTheSurface() {
        double[] seen = new double[3];
        SphereField.Noise3 at = (x, y, z) -> {
            seen[0] = x;
            seen[1] = y;
            seen[2] = z;
            return 0;
        };
        Random random = new Random(1614);
        for (int i = 0; i < 200; i++) {
            double x = (random.nextDouble() * 2 - 1) * 9000;
            double z = (random.nextDouble() * 2 - 1) * 9000;
            double y = random.nextDouble() * 384 - 64;
            double xzScale = random.nextDouble();
            double yScale = random.nextDouble();
            double[] w = {random.nextGaussian() * 4, random.nextGaussian() * 4, random.nextGaussian() * 4};
            double[] p = SphereField.point(x, z, OVERWORLD);
            double[] n = {p[0] / OVERWORLD, p[1] / OVERWORLD, p[2] / OVERWORLD};
            // the block reads at n (R xzScale + y yScale), the coordinator's one rule for 2D and 3D alike
            SphereField.sample(at, p, OVERWORLD, xzScale, y * yScale, 0, 0, 0);
            double reach = OVERWORLD * xzScale + y * yScale;
            assertArrayEquals(new double[] {n[0] * reach, n[1] * reach, n[2] * reach}, seen, 1e-9);
            assertArrayEquals(SphereField.lift(p, OVERWORLD, xzScale, y * yScale), seen, 1e-9);
            // the warp moves the read across the surface: its part along n is gone, the rest is kept
            SphereField.sample(at, p, OVERWORLD, xzScale, y * yScale, w[0], w[1], w[2]);
            double[] moved = {seen[0] - n[0] * reach, seen[1] - n[1] * reach, seen[2] - n[2] * reach};
            double along = w[0] * n[0] + w[1] * n[1] + w[2] * n[2];
            assertEquals(0, moved[0] * n[0] + moved[1] * n[1] + moved[2] * n[2], 1e-9, "no radial warp");
            assertArrayEquals(new double[] {w[0] - along * n[0], w[1] - along * n[1], w[2] - along * n[2]}, moved, 1e-9);
        }
    }

    @Test
    void aSurfaceReadLandsOnItsColumn() {
        // SurfaceSystem reads the badlands pillars at (x / 5, 0, z / 5) and the surface depth at (x, 0, z)
        for (double[] column : new double[][] {{0, 0}, {120, -40}, {-6100, 2300}, {8800, 900}}) {
            double[] p = SphereField.point(column[0], column[1], OVERWORLD);
            assertArrayEquals(SphereField.lift(p, OVERWORLD, 0.2, 0),
                    SphereField.read(column[0] * 0.2, 0, column[1] * 0.2, 0.2, OVERWORLD), 1e-9);
            assertArrayEquals(p, SphereField.read(column[0], 0, column[1], 1, OVERWORLD), 1e-9);
        }
        assertArrayEquals(new double[] {0, OVERWORLD + 7, 0}, SphereField.read(0, 7, 0, 1, OVERWORLD), 1e-9,
                "a read's y runs along the radius");
    }

    @Test
    void evenSamplesCountTheirOwnArea() {
        // By map area, a quarter of the disc lies within half its reach.
        double[][] map = SphereField.evenOnMap(9251, 4000);
        assertEquals(0.25, Arrays.stream(map).filter(c -> Math.hypot(c[0], c[1]) < 9251 / 2.0).count() / 4000.0, 0.002);
        // By ball area, the cap within the equator is (1 - cos 90) / (1 - cos(9251 / R)) of the cap within 9,251.
        double[][] ball = SphereField.evenOnBall(9251, OVERWORLD, 4000);
        double expected = 1 / (1 - Math.cos(9251 / OVERWORLD));
        assertEquals(expected, Arrays.stream(ball).filter(c -> Math.hypot(c[0], c[1]) < OVERWORLD * Math.PI / 2)
                .count() / 4000.0, 0.002);
        assertTrue(Arrays.stream(ball).allMatch(c -> Math.hypot(c[0], c[1]) <= 9251 + 1e-6));
    }

    @Test
    void aRootIsFoundRisingOrFalling() {
        assertEquals(0.3, SphereField.root(t -> t - 0.3, -1, 1, 30), 1e-6);
        assertEquals(0.3, SphereField.root(t -> 0.3 - t, -1, 1, 30), 1e-6);
        assertEquals(1, SphereField.root(t -> t - 5, -1, 1, 30), 0, "no crossing: the nearer end");
    }

    /**
     * The stand-in's correlation between pairs {@code lag} apart in true length (GlobeMap.stepLen), about {@code r}
     * out: along the parallel or out from the centre, read on the ball or (the control) on the flat map.
     */
    private static double correlation(double radius, double r, double lag, boolean alongRim, boolean onBall) {
        Random random = new Random(1612);
        double sum = 0;
        double sumA = 0;
        double sumB = 0;
        double sumAA = 0;
        double sumBB = 0;
        int n = 0;
        for (int seed = 0; seed < 20; seed++) {
            SphereField.Noise3 noise = waves(seed, WAVELENGTH, 256);
            for (int i = 0; i < 1000; i++) {
                double out = r + (random.nextDouble() - 0.5) * WAVELENGTH;
                double bearing = random.nextDouble() * 2 * Math.PI;
                double x = out * Math.cos(bearing);
                double z = out * Math.sin(bearing);
                double bx;
                double bz;
                if (alongRim) {
                    double perBlock = GlobeMap.stepLen(x, z, -z / out, x / out, radius); // true length of a block round
                    double turn = lag / (out * perBlock);
                    bx = out * Math.cos(bearing + turn);
                    bz = out * Math.sin(bearing + turn);
                } else {
                    double perBlock = GlobeMap.stepLen(x, z, x / out, z / out, radius); // 1: out is true
                    bx = (out + lag / perBlock) * Math.cos(bearing);
                    bz = (out + lag / perBlock) * Math.sin(bearing);
                }
                double a = onBall ? read(noise, x, z, radius) : noise.at(x, 0, z);
                double b = onBall ? read(noise, bx, bz, radius) : noise.at(bx, 0, bz);
                sum += a * b;
                sumA += a;
                sumB += b;
                sumAA += a * a;
                sumBB += b * b;
                n++;
            }
        }
        double cov = sum / n - (sumA / n) * (sumB / n);
        return cov / Math.sqrt((sumAA / n - sq(sumA / n)) * (sumBB / n - sq(sumB / n)));
    }

    private static double read(SphereField.Noise3 noise, double x, double z, double radius) {
        return SphereField.sample(noise, SphereField.point(x, z, radius), radius, 1, 0, 0, 0, 0);
    }

    /** Plane waves of one wavelength in uniformly random 3D directions, with unit variance: an isotropic field. */
    private static SphereField.Noise3 waves(long seed, double wavelength, int count) {
        Random random = new Random(seed);
        double k = 2 * Math.PI / wavelength;
        double[][] dir = new double[count][];
        double[] phase = new double[count];
        for (int i = 0; i < count; i++) {
            double y = 2 * random.nextDouble() - 1;
            double a = 2 * Math.PI * random.nextDouble();
            double s = Math.sqrt(1 - y * y);
            dir[i] = new double[] {k * s * Math.cos(a), k * y, k * s * Math.sin(a)};
            phase[i] = 2 * Math.PI * random.nextDouble();
        }
        double scale = Math.sqrt(2.0 / count);
        return (x, y, z) -> {
            double v = 0;
            for (int i = 0; i < count; i++) {
                v += Math.cos(dir[i][0] * x + dir[i][1] * y + dir[i][2] * z + phase[i]);
            }
            return v * scale;
        };
    }

    private static double sinc(double t) {
        return Math.sin(t) / t;
    }

    private static double norm(double[] p) {
        return Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
    }

    private static double sq(double v) {
        return v * v;
    }

    /** #1637: a block column's point is remembered per thread, and is always the column's own point. */
    @Test
    void aBlockColumnsPointIsRememberedAndAlwaysItsOwn() throws InterruptedException {
        Random random = new Random(1637);
        int[] xs = new int[200];
        int[] zs = new int[200];
        for (int i = 0; i < xs.length; i++) {
            xs[i] = random.nextInt(22086) - 11043; // the world border round the Foundry, past the pole included
            zs[i] = random.nextInt(22086) - 11043;
        }
        for (int i = 0; i < 2000; i++) {
            int k = random.nextInt(xs.length);
            double radius = random.nextInt(8) == 0 ? OVERWORLD / 4 : OVERWORLD; // a lower layer's ball now and then
            double[] p = SphereField.point(xs[k], zs[k], radius);
            assertArrayEquals(SphereField.point((double) xs[k], (double) zs[k], radius), p, 0);
            assertSame(p, SphereField.point(xs[k], zs[k], radius), "the same column again is remembered");
        }
        double[] here = SphereField.point(100, 200, OVERWORLD);
        double[][] there = new double[1][];
        Thread other = new Thread(() -> there[0] = SphereField.point(100, 200, OVERWORLD));
        other.start();
        other.join();
        assertArrayEquals(here, there[0], 0);
        assertTrue(here != there[0], "each thread remembers its own column");
        double[] held = SphereField.point(5, 5, OVERWORLD);
        double[] copy = held.clone();
        SphereField.point(6, 5, OVERWORLD);
        assertArrayEquals(copy, held, 0, "a point still held is not overwritten by the next column");
    }
}
