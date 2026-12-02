package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.world.globe.GlobeMap;
import com.cybersicilian.exile_wilderness.world.rings.RingCells;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Regions grown on the ball (#1617): over the overworld's ring cells on its sphere, sites kept in proportion to ball
 * area and growth measured on the ball make regions as many per km² of ball, and as round on the ball, from the Wake
 * to the Outlands. Read from even points over the ball, on level ground, so only the geometry speaks.
 */
class RegionGlobeTest {
    static final long[] SEEDS = {2027L, 20261201L, 1L};
    /** The overworld's sphere: the Boundary Seas' pole (10,019) over pi. */
    static final double R = 10019 / Math.PI;
    /** Bands out from the Foundry: the rings' radii, to the land's circle. */
    static final double[] BANDS = {0, 1200, 3000, 5400, 7800, 9763};
    /** Even points over the ball: about 47 to a ring cell. */
    static final int POINTS = 60_000;
    /** Regions with fewer points than this (about four cells) are too small to have a shape. */
    static final int SHAPED = 180;

    /** Every point within reach on the ball maps inside Ball.box: RegionSites.near scans only that box. */
    @Test
    void theReachBoxHoldsEveryPointWithinReach() {
        Ball ball = new Ball(R);
        Random rnd = new Random(1617);
        for (int t = 0; t < 2000; t++) {
            double r = 10019 * Math.sqrt(rnd.nextDouble());
            double a = 2 * Math.PI * rnd.nextDouble();
            double x = r * Math.cos(a);
            double z = r * Math.sin(a);
            double d = 50 + 2950 * rnd.nextDouble();
            double[] box = ball.box(x, z, d);
            double[] u = GlobeMap.toSphere(x, z, R);
            for (int i = 0; i < 3; i++) {
                u[i] /= R;
            }
            for (int q = 0; q < 50; q++) {
                double[] v = {rnd.nextGaussian(), rnd.nextGaussian(), rnd.nextGaussian()};
                double dot = v[0] * u[0] + v[1] * u[1] + v[2] * u[2];
                double len = 0;
                for (int i = 0; i < 3; i++) {
                    v[i] -= dot * u[i];
                    len += v[i] * v[i];
                }
                double s = (q == 0 ? 1 : rnd.nextDouble()) * d / R;
                double[] p = new double[3];
                for (int i = 0; i < 3; i++) {
                    p[i] = R * (Math.cos(s) * u[i] + Math.sin(s) * v[i] / Math.sqrt(len));
                }
                double[] m = GlobeMap.fromSphere(p[0], p[1], p[2], R);
                String at = "reach " + d + " from " + x + ", " + z + ": " + m[0] + ", " + m[1];
                assertTrue(m[0] >= box[0] - 1e-6 && m[1] >= box[1] - 1e-6, at);
                assertTrue(m[0] <= box[2] + 1e-6 && m[1] <= box[3] + 1e-6, at);
            }
        }
    }

    /*
     * Measured, sites (24 seeds pooled), per km² of ball by band from the Foundry out: 1.12, 0.99, 1.02, 0.94, 0.90.
     * Kept on the flat map instead, the last band would hold 7.4 times as many per km² of ball as the first.
     */
    @Test
    void sitesStandAsThickPerKm2OfBallFromTheFoundryToTheRim() {
        int seeds = 24;
        int[] count = new int[BANDS.length - 1];
        for (long seed = 1; seed <= seeds; seed++) {
            RegionSites sites = new RegionSites(seed, 960, new Ball(R));
            for (int i = -25; i <= 25; i++) {
                for (int j = -25; j <= 25; j++) {
                    if (sites.occupied(i, j)) {
                        RegionSites.Site s = sites.at(i, j, 0);
                        int b = band(Math.hypot(s.x(), s.z()));
                        if (b >= 0) {
                            count[b]++;
                        }
                    }
                }
            }
        }
        double all = 0;
        double km2 = 0;
        double[] per = new double[count.length];
        for (int b = 0; b < count.length; b++) {
            double area = seeds * 2 * Math.PI * R * R * (Math.cos(BANDS[b] / R) - Math.cos(BANDS[b + 1] / R)) / 1e6;
            per[b] = count[b] / area;
            all += count[b];
            km2 += area;
        }
        for (int b = 0; b < count.length; b++) {
            double ratio = per[b] / (all / km2);
            assertTrue(Math.abs(ratio - 1) < 0.2, "band " + BANDS[b] + "-" + BANDS[b + 1] + ": " + per[b] + " sites per km² vs " + all / km2);
        }
    }

    /** Per ring: its regions, its land's ball area in km², and its shaped regions' mean aspect on the ball and map
     * and mean spread along the ring over across it, on the ball. */
    record Ring(int regions, double km2, double ball, double map, double alongOut) {
        double perKm2() {
            return regions / km2;
        }
    }

    static Ring[] census(long seed) {
        RingCells cells = GeoFixtures.globe(seed);
        Regions regions = new Regions(seed, cells, 960, 9);
        double r = cells.sphereRadius();
        double km2 = 4 * Math.PI * r * r / POINTS / 1e6;
        Map<Region.Key, List<double[]>> onBall = new HashMap<>();
        Map<Region.Key, List<double[]>> onMap = new HashMap<>();
        for (double[] p : GeoFixtures.even(POINTS, r)) {
            double[] m = GlobeMap.fromSphere(p[0], p[1], p[2], r);
            int x = (int) Math.floor(m[0]);
            int z = (int) Math.floor(m[1]);
            if (cells.boundarySea(x, z)) {
                continue;
            }
            Region.Key k = regions.keyAt(x, z);
            onBall.computeIfAbsent(k, q -> new ArrayList<>()).add(p);
            onMap.computeIfAbsent(k, q -> new ArrayList<>()).add(m);
        }
        int n = cells.ringCount();
        double[][] sums = new double[n][6]; // regions, points, shaped, aspect on the ball, on the map, along/out
        onBall.forEach((k, ps) -> {
            if (k.ring() < 0 || k.ring() >= n) {
                return; // the Boundary Seas (a cell centred past the land's circle), or beyond the last ring
            }
            double[] s = sums[k.ring()];
            s[0]++;
            s[1] += ps.size();
            if (ps.size() >= SHAPED) {
                s[2]++;
                s[3] += GeoFixtures.aspectOnBall(ps);
                s[4] += GeoFixtures.aspect(onMap.get(k));
                s[5] += alongOut(ps);
            }
        });
        Ring[] out = new Ring[n];
        for (int k = 0; k < n; k++) {
            double[] s = sums[k];
            double shaped = Math.max(1, s[2]);
            out[k] = new Ring((int) s[0], s[1] * km2, s[3] / shaped, s[4] / shaped, s[5] / shaped);
        }
        return out;
    }

    /**
     * A region's spread along the ring (east-west about the Foundry's pole) over its spread out from the Foundry, on
     * the ball: 1 for a region that leans neither way. Fields sampled on the map, not the ball, drew rim regions out
     * toward the Foundry (0.75 in the Outlands).
     */
    static double alongOut(List<double[]> ps) {
        double[] m = new double[3];
        ps.forEach(p -> { for (int a = 0; a < 3; a++) m[a] += p[a] / ps.size(); });
        double phi = Math.acos(m[1] / Math.sqrt(m[0] * m[0] + m[1] * m[1] + m[2] * m[2]));
        double lam = Math.atan2(m[2], m[0]);
        double[] out = {Math.cos(phi) * Math.cos(lam), -Math.sin(phi), Math.cos(phi) * Math.sin(lam)};
        double[] along = {-Math.sin(lam), 0, Math.cos(lam)};
        double vo = 0;
        double va = 0;
        for (double[] p : ps) {
            double o = 0;
            double a = 0;
            for (int i = 0; i < 3; i++) {
                o += (p[i] - m[i]) * out[i];
                a += (p[i] - m[i]) * along[i];
            }
            vo += o * o;
            va += a * a;
        }
        return Math.sqrt(va / vo);
    }

    /*
     * Measured on seeds 2027, 20261201 and 1, regions per km² of ball, Wake to Outlands: 1.29 1.34 0.88 0.90 1.72;
     * 1.62 1.07 0.90 1.03 1.08; 1.06 0.94 1.04 1.22 1.41 (the Outlands run high on these three seeds because their
     * sites do: 1.55 per km² against 0.90 over 24 seeds). Aspect on the ball 1.41-1.77 in the inner rings and
     * 1.77-1.92 in the Outlands, against 4.5-5.3 on the map there; along/out 0.97 in the Outlands.
     */
    @Test
    void regionsAreAsManyAndAsRoundOnTheBallFromTheWakeToTheOutlands() {
        Ring[][] bySeed = new Ring[SEEDS.length][];
        for (int s = 0; s < SEEDS.length; s++) {
            bySeed[s] = census(SEEDS[s]);
        }
        int n = bySeed[0].length;
        double[] regions = new double[n];
        double[] km2 = new double[n];
        double[] ball = new double[n];
        double[] map = new double[n];
        double[] alongOut = new double[n];
        for (Ring[] rings : bySeed) {
            for (int k = 0; k < n; k++) {
                regions[k] += rings[k].regions();
                km2[k] += rings[k].km2();
                ball[k] += rings[k].ball() / SEEDS.length;
                map[k] += rings[k].map() / SEEDS.length;
                alongOut[k] += rings[k].alongOut() / SEEDS.length;
            }
        }
        double mean = 0;
        double area = 0;
        double inner = 0;
        for (int k = 0; k < n; k++) {
            mean += regions[k];
            area += km2[k];
            if (k > 0 && k < n - 1) {
                inner += ball[k] / (n - 2);
            }
        }
        mean /= area;
        StringBuilder seen = new StringBuilder();
        for (int k = 0; k < n; k++) {
            seen.append(String.format(" ring %d: %.2f per km², aspect ball %.2f map %.2f, along/out %.2f;",
                    k, regions[k] / km2[k] / mean, ball[k], map[k], alongOut[k]));
        }
        for (int k = 1; k < n; k++) { // the Wake is too small (about 15 regions over three seeds) to count
            double ratio = regions[k] / km2[k] / mean;
            assertTrue(ratio > 0.7 && ratio < 1.5, "ring " + k + " has " + ratio + " of the mean regions per km²:" + seen);
        }
        int last = n - 1;
        assertTrue(ball[last] < 1.3 * inner, "the Outlands' aspect on the ball " + ball[last] + " vs " + inner + ":" + seen);
        assertTrue(map[last] > 2 * ball[last], "the Outlands' aspect on the map " + map[last] + ":" + seen);
        assertTrue(alongOut[last] > 0.85 && alongOut[last] < 1.2, "the Outlands lean " + alongOut[last] + ":" + seen);
    }

    private static int band(double r) {
        for (int b = 0; b + 1 < BANDS.length; b++) {
            if (r >= BANDS[b] && r < BANDS[b + 1]) {
                return b;
            }
        }
        return -1;
    }
}
