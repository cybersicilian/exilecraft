package com.cybersicilian.exile_wilderness.world.sky;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CloudCoverTest {
    @Test
    void theLowlandSkyIsBrokenCloud() {
        int covered = 0;
        int open = 0;
        int samples = 0;
        for (int x = -20000; x < 20000; x += 37) {
            for (int z = -20000; z < 20000; z += 41) {
                float c = CloudCover.broken(x, z, 0);
                assertTrue(c >= 0f && c <= 1f);
                covered += c >= 0.5f ? 1 : 0;
                open += c < 0.1f ? 1 : 0;
                samples++;
            }
        }
        double share = covered / (double) samples;
        assertTrue(share > 0.45 && share < 0.8, "most of the sky is cloud, not all: " + share);
        assertTrue(open / (double) samples > 0.15, "and there are breaks for the sun: " + open / (double) samples);
    }

    @Test
    void theBreaksDriftEastAndChangeSmoothly() {
        assertEquals(CloudCover.broken(1000, 500, 0), CloudCover.broken(1300, 500, 300), 1e-6);
        for (int x = 0; x < 2000; x++) {
            float a = CloudCover.broken(x, 77, 0);
            float b = CloudCover.broken(x + 1, 77, 0);
            assertTrue(Math.abs(a - b) < 0.15f, "no seams in the layer at x " + x);
        }
    }

    @Test
    void mountainsCloseTheLayerOutToTheirReach() {
        float reach = CloudCover.reach(192);
        assertEquals(1f, CloudCover.lent(0, reach));
        assertEquals(1f, CloudCover.lent(reach, reach));
        assertEquals(0f, CloudCover.lent(reach + CloudCover.THIN_OUT, reach));
        assertTrue(CloudCover.lent(reach + CloudCover.THIN_OUT / 2, reach) > 0f);
    }

    @Test
    void mountainBillowsPreserveClosureAndFadeSmoothly() {
        float reach = CloudCover.reach(192);
        float min = 1f, max = 0f;
        for (int x = -500; x < 500; x++) {
            assertEquals(1f, CloudCover.lent(reach, reach, x, 77));
            assertEquals(0f, CloudCover.lent(reach + 2 * CloudCover.THIN_OUT, reach, x, 77));
            float a = CloudCover.lent(reach + CloudCover.THIN_OUT, reach, x, 77);
            float b = CloudCover.lent(reach + CloudCover.THIN_OUT, reach, x + 1, 77);
            assertTrue(Math.abs(a - b) < 0.1f);
            min = Math.min(min, a);
            max = Math.max(max, a);
        }
        assertTrue(max - min > 0.1f, "the fade edge varies with position");
    }

    @Test
    void theReachHidesWhereTheOverworldStopsFromUnderTheLayer() {
        for (float far : new float[] {64, 192, 512}) {
            float reach = CloudCover.reach(far);
            for (double eye = -64; eye <= Welkin.FOG_BELOW; eye += 4) {
                for (double d = 0; d <= far; d += 4) {
                    // where the line from the eye to a point at the top, d blocks off, passes the underside
                    double short_ = d * (Welkin.OVERWORLD_TOP - Welkin.DECK_BASE) / (Welkin.OVERWORLD_TOP - eye);
                    assertTrue(short_ + 16 <= reach + 1e-3, "far " + far + ", eye " + eye + ", d " + d);
                }
            }
        }
    }

    @Test
    void distancesAreOctagonalNeverShort() {
        int size = 21;
        boolean[] tall = new boolean[size * size];
        int[][] peaks = {{10, 10}, {3, 17}, {18, 2}};
        for (int[] p : peaks) {
            tall[p[0] * size + p[1]] = true;
        }
        float[] out = new float[size * size];
        CloudCover.distances(tall, size, out);
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                double truth = Double.MAX_VALUE;
                for (int[] p : peaks) {
                    truth = Math.min(truth, Math.hypot(i - p[0], j - p[1]));
                }
                float d = out[i * size + j];
                assertTrue(d >= truth - 1e-4, "never short at " + i + ", " + j);
                assertTrue(d <= truth * CloudCover.OCTAGON + 1e-4, "at most an octagon long at " + i + ", " + j);
            }
        }
        assertEquals(0f, out[10 * size + 10]);
        assertEquals(1f, out[10 * size + 11], 1e-6);
        assertEquals((float) Math.sqrt(2), out[11 * size + 11], 1e-6);
    }

    @Test
    void chunksApartNeverOverstateTheGap() {
        for (int a = 0; a < 40; a++) {
            for (int b = 0; b <= a; b++) {
                float chunks = a + b * (float) (Math.sqrt(2) - 1); // the octagonal distance of (a, b)
                double nearest = Math.max(0, Math.hypot(a, b) * 16 - 16 * Math.sqrt(2)); // corner to corner, at best
                assertTrue(CloudCover.blocksApart(chunks) <= nearest + 1e-3, a + ", " + b);
            }
        }
    }

    @Test
    void noMountainsMeansNoClosedCloud() {
        int size = 5;
        float[] out = new float[size * size];
        CloudCover.distances(new boolean[size * size], size, out);
        for (float d : out) {
            assertEquals(Float.POSITIVE_INFINITY, d);
        }
    }
}
