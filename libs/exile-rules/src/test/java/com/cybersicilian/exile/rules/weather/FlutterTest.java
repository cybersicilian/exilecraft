package com.cybersicilian.exile.rules.weather;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FlutterTest {
    private static final int COLUMNS = 12;

    private static float[] cloth(double strength, double phase) {
        float[] out = new float[(COLUMNS + 1) * Flutter.STRIDE];
        Flutter.cloth(out, COLUMNS, 1.5, strength, phase);
        return out;
    }

    /** The widest the free end swings to either side over a whole lap of the wave. */
    private static double swing(double strength) {
        double most = 0;
        for (double p = 0; p < 2 * Math.PI; p += 0.1) {
            most = Math.max(most, Math.abs(cloth(strength, p)[COLUMNS * Flutter.STRIDE + 1]));
        }
        return most;
    }

    @Test
    void theClothIsFastToItsPoleAndNeverStretches() {
        for (double p = 0; p < 7; p += 0.5) {
            float[] c = cloth(1.5, p);
            assertEquals(0, c[0]);
            assertEquals(0, c[1]);
            assertEquals(0, c[2]);
            for (int i = 0; i < COLUMNS; i++) {
                int a = i * Flutter.STRIDE, b = a + Flutter.STRIDE;
                assertEquals(1.5 / COLUMNS, Math.hypot(c[b] - c[a], c[b + 1] - c[a + 1]), 1e-5);
                assertTrue(c[b] > c[a], "the cloth never folds back on the pole");
            }
        }
    }

    @Test
    void aGaleSwingsItFartherAndFasterThanACalm() {
        assertTrue(swing(Flutter.LEAST) > 0.02, "it still moves when calm");
        assertTrue(swing(Flutter.MOST) > 1.5 * swing(Flutter.LEAST));
        assertTrue(Flutter.speed(Flutter.MOST) > 3 * Flutter.speed(Flutter.LEAST));
    }

    @Test
    void theFreeEndSagsOnlyInSlackWind() {
        int end = COLUMNS * Flutter.STRIDE + 2;
        assertTrue(cloth(Flutter.LEAST, 0)[end] > 0.1);
        assertEquals(0, cloth(1, 0)[end]);
        assertEquals(0, cloth(Flutter.MOST, 0)[end]);
    }

    @Test
    void windIsHeldInBoundsAndRoofsTakeMostOfIt() {
        assertEquals(Flutter.LEAST, Flutter.strength(0));
        assertEquals(Flutter.MOST, Flutter.strength(9));
        assertEquals(1, Flutter.shelter(15), 1e-9);
        assertTrue(Flutter.shelter(0) < 0.5);
    }
}
