package com.cybersicilian.exile_wilderness.world.globe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.geo.Seeded;
import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Counted things stand evenly on the ball (#1617): settlements and wayside finds on a spacing grid, thinned by
 * {@link GlobeDensity#keep} as {@code exile_wilderness:globe_spread} and {@link GlobeThinned} (#1628) thin them, come
 * out as thick per km² of ground in every ring from the Wake to the Outlands; the grid alone piles them up toward the
 * rim.
 */
class GlobeDensityTest {
    /** The overworld's sphere as BoundarySea reads it (rings/overworld.json: sphere_radius 3,189). */
    private static final double R = Math.round(Math.PI * 3189) / Math.PI;
    /** The rings' outer radii (rings/overworld.json), the Outlands cut at the Boundary Sea's inner shore. */
    private static final double[] RINGS = {0, 1200, 3000, 5400, 7800, 9763};
    private static final String[] NAMES = {"wake", "settling", "frontier", "hardlands", "outlands"};

    /** Candidates per ring of a random spread (vanilla's: one chunk per spacing cell), kept on the ball or not. */
    private static double[] perGround(int spacing, int separation, int salts, boolean thin) {
        double[] count = new double[RINGS.length - 1];
        int reach = (int) Math.ceil(RINGS[RINGS.length - 1] / 16 / spacing) + 1;
        for (int salt = 0; salt < salts; salt++) {
            long seed = 0x5EEDL * 31 + salt;
            for (int gx = -reach; gx <= reach; gx++) {
                for (int gz = -reach; gz <= reach; gz++) {
                    long h = Seeded.hash(seed, gx, gz, salt);
                    int cx = gx * spacing + Seeded.index(h, spacing - separation);
                    int cz = gz * spacing + Seeded.index(Seeded.mix(h, 1), spacing - separation);
                    int ring = ring(Math.hypot(cx * 16 + 8, cz * 16 + 8));
                    if (ring >= 0 && (!thin || GlobeDensity.keep(seed, salt, cx, cz, R))) {
                        count[ring]++;
                    }
                }
            }
        }
        for (int i = 0; i < count.length; i++) {
            count[i] /= GlobeDensity.annulusArea(RINGS[i], RINGS[i + 1], R) / 1e6 * salts; // per km² of ball
        }
        return count;
    }

    private static int ring(double r) {
        for (int i = 0; i < RINGS.length - 1; i++) {
            if (r < RINGS[i + 1]) {
                return i;
            }
        }
        return -1;
    }

    private static String show(double[] d) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < d.length; i++) {
            s.append(String.format("%s %.3f  ", NAMES[i], d[i]));
        }
        return s.toString();
    }

    /**
     * Settlements at the villages' spread (spacing 44, separation 14), wayside finds at the wells' (34, 12), and a Moogs
     * set (advanced_random_spread at mes:astral_hideaway's 40, 18), whose grid is vanilla's and which
     * {@link GlobeThinned} keeps with the same {@link GlobeDensity#keep} (#1628).
     */
    @Test
    void thinnedSpreadsStandEvenlyPerAreaOfBall() {
        for (int[] spread : new int[][] {{44, 14, 400}, {34, 12, 300}, {40, 18, 400}}) {
            double[] thinned = perGround(spread[0], spread[1], spread[2], true);
            double mean = Arrays.stream(thinned).average().orElseThrow();
            for (double d : thinned) {
                assertEquals(mean, d, 0.08 * mean, "uneven on the ball at " + Arrays.toString(spread) + ": " + show(thinned));
            }
            double[] grid = perGround(spread[0], spread[1], spread[2], false);
            assertTrue(grid[4] > 4 * grid[0], "the bare grid piles up toward the rim: " + show(grid));
        }
    }

    @Test
    void flatGroundKeepsEverything() {
        Random random = new Random(1617);
        for (int i = 0; i < 1000; i++) {
            int cx = random.nextInt(2000) - 1000;
            int cz = random.nextInt(2000) - 1000;
            assertTrue(GlobeDensity.keep(random.nextLong(), random.nextInt(), cx, cz, 0));
        }
        assertEquals(1, GlobeDensity.keepChance(9000, 0, 0));
        assertEquals(Math.PI * (300 * 300 - 100 * 100), GlobeDensity.annulusArea(100, 300, 0), 1e-6);
    }

    /** The keep is a pure function of the seed, the salt and the chunk: generation, /locate and maps agree. */
    @Test
    void theKeepIsRepeatable() {
        Random random = new Random(1);
        for (int i = 0; i < 1000; i++) {
            long seed = random.nextLong();
            int salt = random.nextInt();
            int cx = random.nextInt(1200) - 600;
            int cz = random.nextInt(1200) - 600;
            assertEquals(GlobeDensity.keep(seed, salt, cx, cz, R), GlobeDensity.keep(seed, salt, cx, cz, R));
        }
    }

    @Test
    void theBallsAreaAddsUp() {
        double pole = Math.PI * R;
        assertEquals(4 * Math.PI * R * R, GlobeDensity.annulusArea(0, pole, R), 1e-6 * R * R);
        double split = GlobeDensity.equalAreaRadius(0, pole, 0.5, R);
        assertEquals(Math.PI / 2 * R, split, 1e-6, "half the ball lies within the equator");
        for (double share : new double[] {0.1, 0.37, 0.8}) {
            double r = GlobeDensity.equalAreaRadius(1200, 9763, share, R);
            assertEquals(share, GlobeDensity.annulusArea(1200, r, R) / GlobeDensity.annulusArea(1200, 9763, R), 1e-9);
            double flat = GlobeDensity.equalAreaRadius(1200, 9763, share, 0);
            assertEquals(share, GlobeDensity.annulusArea(1200, flat, 0) / GlobeDensity.annulusArea(1200, 9763, 0), 1e-9);
        }
    }

    /** Roads measure on the ball: a short step is its arc, and the chord bounds every route from below. */
    @Test
    void theGlobeMetricMeasuresTheGround() {
        GlobeMetric m = new GlobeMetric(R);
        Random random = new Random(7);
        for (int i = 0; i < 1000; i++) {
            double x = random.nextDouble() * 19000 - 9500;
            double z = random.nextDouble() * 19000 - 9500;
            if (Math.hypot(x, z) > 9700) {
                continue;
            }
            double dx = random.nextDouble() * 32 - 16;
            double dz = random.nextDouble() * 32 - 16;
            double arc = m.distance(x, z, x + dx, z + dz);
            assertEquals(arc, m.step(x, z, dx, dz), 0.02 * Math.hypot(dx, dz) + 1e-6, "a short step is its arc");
            double bx = random.nextDouble() * 19000 - 9500;
            double bz = random.nextDouble() * 19000 - 9500;
            assertTrue(m.bound(x, z, bx, bz) <= m.distance(x, z, bx, bz) + 1e-6);
        }
        // Along the rim a map step covers less ground than its length; toward the centre it is true.
        assertEquals(16, m.step(8000, 0, -16, 0), 1e-9);
        assertEquals(16 * GlobeMap.areaScale(8000, R), m.step(8000, 0, 0, 16), 1e-9);
    }
}
