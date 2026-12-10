package com.cybersicilian.exile.rules.weather;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Dawn mist in low humid ground, and the bow after rain (#1784). */
class DawnMistRainbowTest {
    private static double sin(double degrees) { return Math.sin(Math.toRadians(degrees)); }

    private static double mist(double altitude, boolean morning) {
        return DawnMist.strength(sin(altitude), morning, 0.8, 8, 0, 12);
    }

    @Test
    void mistIsForCoolHumidHollowsAtDawn() {
        assertEquals(1, mist(2, true), 1e-9);
        assertEquals(0, mist(2, false), "the same sun at dusk brings none");
        assertEquals(0, mist(-15, true), "not at night");
        assertEquals(0, mist(30, true), "burnt off");
        assertEquals(0, DawnMist.strength(sin(2), true, 0.8, 8, 0, 0), "none on a hill");
        assertEquals(0, DawnMist.strength(sin(2), true, 0.0, 8, 0, 12), "none in a desert");
        assertEquals(0, DawnMist.strength(sin(2), true, 0.8, 30, 0, 12), "none in the heat");
        assertTrue(DawnMist.strength(sin(2), true, 0.4, 8, 1, 12) > DawnMist.strength(sin(2), true, 0.4, 8, 0, 12),
                "rain the night before thickens it");
    }

    @Test
    void mistHasATop() {
        assertEquals(1, DawnMist.at(64, 70));
        assertEquals(0, DawnMist.at(70 + DawnMist.TOP_FADE, 70));
    }

    @Test
    void theBowStandsAfterRainWhileTheSunIsLow() {
        assertEquals(1, Rainbow.strength(60, sin(20)), 1e-9);
        assertEquals(0, Rainbow.strength(-1, sin(20)), "not while it rains");
        assertEquals(0, Rainbow.strength(Rainbow.GONE, sin(20)));
        assertEquals(0, Rainbow.strength(60, sin(-3)), "no sun, no bow");
        assertEquals(0, Rainbow.strength(60, sin(50)), "the whole bow is under the horizon");
    }
}
