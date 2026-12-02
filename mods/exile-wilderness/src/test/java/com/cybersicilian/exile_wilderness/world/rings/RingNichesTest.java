package com.cybersicilian.exile_wilderness.world.rings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.world.globe.SphereField;
import java.util.function.ToIntBiFunction;
import org.junit.jupiter.api.Test;

/**
 * RingNiches weighs each column of its map grid by the ball area it stands for (#1639), so a niche's share of the
 * samples is its share of the ball, as an even sampling of the ball gives it.
 */
class RingNichesTest {
    /** The overworld's sphere (boundary_sea.sphere_radius), the land's circle and the niches' grid. */
    private static final double SPHERE = 3189;
    private static final double LAND = 9763;
    private static final int REACH = 11043;
    private static final int SPACING = 384;

    /** A stand-in biome map: four "biomes", by band (inside or outside 6,000) and by side (east or west). */
    private static final ToIntBiFunction<Double, Double> BIOME =
            (x, z) -> (Math.hypot(x, z) < 6000 ? 0 : 2) + (x < 0 ? 0 : 1);

    @Test
    void weightedGridGivesShareByBallArea() {
        double[] grid = gridShares(SPHERE);
        double[] ball = ballShares();
        for (int b = 0; b < 4; b++) {
            assertEquals(ball[b], grid[b], 0.01, "biome " + b + " on the weighted grid against even on the ball");
        }
        double[] flat = gridShares(0);
        // Unweighted, the outer band (biomes 2 and 3) is overstated: the map's annulus is far more of the disc than of the ball.
        assertTrue(flat[2] + flat[3] > ball[2] + ball[3] + 0.2, "the flat grid overstates the rim");
    }

    @Test
    void weightIsOneAtTheCentreFallsTowardThePoleAndIsNoughtPastIt() {
        assertEquals(1, RingNiches.weight(0, 0, SPHERE), 1e-12);
        assertEquals(1, RingNiches.weight(9000, 0, 0), 1e-12);
        double pole = Math.PI * SPHERE;
        assertTrue(RingNiches.weight(0, 9000, SPHERE) < RingNiches.weight(0, 5000, SPHERE));
        assertEquals(1 / 8.98, RingNiches.weight(9000, 0, SPHERE), 0.001);
        assertEquals(0, RingNiches.weight(pole + 100, 0, SPHERE), 1e-12);
        assertEquals(0, RingNiches.weight(REACH, REACH, SPHERE), 1e-12);
    }

    /** Shares of the four biomes on the niches' grid inside the land's circle, each column weighed as RingNiches does. */
    private static double[] gridShares(double sphere) {
        double[] s = new double[4];
        double total = 0;
        for (int x = -REACH; x <= REACH; x += SPACING) {
            for (int z = -REACH; z <= REACH; z += SPACING) {
                double w = RingNiches.weight(x, z, sphere);
                if (w > 0 && Math.hypot(x, z) < LAND) {
                    s[BIOME.applyAsInt((double) x, (double) z)] += w;
                    total += w;
                }
            }
        }
        for (int b = 0; b < 4; b++) {
            s[b] /= total;
        }
        return s;
    }

    private static double[] ballShares() {
        double[][] pts = SphereField.evenOnBall(LAND, SPHERE, 40000);
        double[] s = new double[4];
        for (double[] p : pts) {
            s[BIOME.applyAsInt(p[0], p[1])] += 1.0 / pts.length;
        }
        return s;
    }
}
