package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.world.globe.GlobeMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Cells laid on the ball (#1615; docs/globe.md § Generated on the sphere): a column's cell is the centre nearest its
 * warped ball point by chord, and cells are the same size and as round on the ball from the Foundry to the rim, while
 * on the map they stretch along the rim by 1 / areaScale.
 */
class SphereCellsTest {
    /** The overworld's sphere: the Boundary Seas' pole (10,019) over pi. */
    static final double R = 10019 / Math.PI;
    static final long[] SEEDS = {2027L, 20261201L, 1L};

    @Test
    void cellAtIsTheNearestCentreByChord() {
        for (long seed : SEEDS) {
            SphereCells cells = new SphereCells(seed, R, 320, 96);
            Random rnd = new Random(seed);
            for (int t = 0; t < 1500; t++) {
                // Even over the map out past the south pole, where a column is read over it.
                double r = 10400 * Math.sqrt(rnd.nextDouble());
                double a = 2 * Math.PI * rnd.nextDouble();
                double x = r * Math.cos(a);
                double z = r * Math.sin(a);
                double[] w = cells.warped(x, z);
                long best = -1;
                double bestD = Double.POSITIVE_INFINITY;
                for (int n = 0; n < cells.count(); n++) {
                    double d = GlobeMap.chord2(w, cells.point(cells.key(n)));
                    if (d < bestD || (d == bestD && cells.key(n) < best)) {
                        bestD = d;
                        best = cells.key(n);
                    }
                }
                assertEquals(best, cells.cellAt(x, z), "seed " + seed + " at " + x + ", " + z);
            }
        }
    }

    @Test
    void centresLieOnTheBallAboutOnePerCellSquared() {
        for (long seed : SEEDS) {
            SphereCells cells = new SphereCells(seed, R, 320, 96);
            double want = 4 * Math.PI * R * R / (320.0 * 320.0);
            assertTrue(Math.abs(cells.count() - want) < 0.05 * want, "seed " + seed + ": " + cells.count() + " cells");
            for (int n = 0; n < cells.count(); n++) {
                double[] p = cells.point(cells.key(n));
                assertEquals(R, Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]), 1e-6);
                double[] m = cells.centre(cells.key(n));
                assertEquals(0, Math.sqrt(GlobeMap.chord2(p, GlobeMap.toSphere(m[0], m[1], R))), 1e-6);
            }
        }
    }

    /** Distance bands out from the Foundry, by a cell's centre: the rings' radii, to the land's circle. */
    static final double[] BANDS = {0, 3000, 5400, 7800, 9763};

    /*
     * Measured on seeds 2027, 20261201 and 1 (150,000 even points): every band's cells are 99,500-110,500 blocks² of
     * ball (mean 104,000), and their aspect on the ball is 1.51-1.66 in every band, Foundry to rim. On the map it is
     * 1.6 by the Foundry, 2.7-2.9 in the Hardlands' band and 6.7-6.9 past 7,800.
     */
    @Test
    void cellsAreEvenAndRoundOnTheBallButLongOnTheMapsRim() {
        for (long seed : SEEDS) {
            SphereCells cells = new SphereCells(seed, R, 320, 96);
            double[][] points = GeoFixtures.even(150_000, R);
            Map<Long, List<double[]>> onBall = new HashMap<>();
            Map<Long, List<double[]>> onMap = new HashMap<>();
            for (double[] p : points) {
                double[] m = GlobeMap.fromSphere(p[0], p[1], p[2], R);
                long c = cells.cellAt(m[0], m[1]);
                onBall.computeIfAbsent(c, k -> new ArrayList<>()).add(p);
                onMap.computeIfAbsent(c, k -> new ArrayList<>()).add(m);
            }
            double perPoint = 4 * Math.PI * R * R / points.length;
            double[][] sums = new double[BANDS.length - 1][4]; // cells, ball area, aspect on the ball, on the map
            onBall.forEach((c, ps) -> {
                double[] m = cells.centre(c);
                int band = band(Math.hypot(m[0], m[1]));
                if (band < 0) {
                    return;
                }
                sums[band][0]++;
                sums[band][1] += ps.size() * perPoint;
                sums[band][2] += GeoFixtures.aspectOnBall(ps);
                sums[band][3] += GeoFixtures.aspect(onMap.get(c));
            });
            double area = 0;
            for (double[] s : sums) {
                area += s[1] / s[0] / sums.length;
            }
            for (int b = 0; b < sums.length; b++) {
                double cellArea = sums[b][1] / sums[b][0];
                double ball = sums[b][2] / sums[b][0];
                double map = sums[b][3] / sums[b][0];
                String at = "seed " + seed + ", band " + BANDS[b] + "-" + BANDS[b + 1];
                assertTrue(Math.abs(cellArea / area - 1) < 0.08, at + ": " + cellArea + " blocks² of ball vs " + area);
                assertTrue(ball < 1.9, at + ": aspect on the ball " + ball);
                if (b == sums.length - 1) {
                    double inner = sums[0][2] / sums[0][0];
                    assertTrue(ball < 1.15 * inner, at + ": aspect on the ball " + ball + " vs " + inner + " by the Foundry");
                    assertTrue(map > 2.5 * ball, at + ": aspect on the map " + map + " vs " + ball + " on the ball");
                }
            }
        }
    }

    private static int band(double r) {
        for (int b = 0; b + 1 < BANDS.length; b++) {
            if (r < BANDS[b + 1]) {
                return b;
            }
        }
        return -1;
    }

    @Test
    void theRimIsReadOverThePole() {
        SphereCells cells = new SphereCells(2027L, R, 320, 96);
        double pole = Math.PI * R;
        for (int deg = 0; deg < 360; deg += 7) {
            double a = Math.toRadians(deg);
            double d = 150 + deg;
            // d past the rim on one bearing is d short of it on the opposite one.
            assertEquals(cells.cellAt(-(pole - d) * Math.cos(a), -(pole - d) * Math.sin(a)),
                    cells.cellAt((pole + d) * Math.cos(a), (pole + d) * Math.sin(a)));
        }
    }

    @Test
    void hash3FoldsYIntoTheTwoDimensionalHash() {
        assertEquals(Seeded.hash(7L, 3, 5, 9), Seeded.hash3(7L, 3, 0, 5, 9));
        assertTrue(Seeded.hash3(7L, 3, 1, 5, 9) != Seeded.hash3(7L, 3, -1, 5, 9));
        double n = Seeded.noise3(7L, 2.5, -1.25, 0.75, 11);
        assertTrue(n >= 0 && n < 1, "noise " + n);
        assertEquals(Seeded.unit(Seeded.hash3(7L, 2, -1, 0, 11)), Seeded.noise3(7L, 2, -1, 0, 11), 1e-15);
    }
}
