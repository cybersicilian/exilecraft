package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CampRulesTest {
    private static CampRules.Weather w(boolean sky, boolean day, boolean rain, int sides, boolean fire, double temp) {
        return new CampRules.Weather(sky, day, rain, sides, fire, temp);
    }

    @Test
    void shadeOnAStillDayDriesAsWritten() {
        assertEquals(1.0, CampRules.dryingRate(w(false, true, false, 0, false, 0.8)), 1e-9);
    }

    @Test
    void sunAndWindDryFaster() {
        double shade = CampRules.dryingRate(w(false, true, false, 0, false, 0.8));
        double sun = CampRules.dryingRate(w(true, true, false, 0, false, 0.8));
        double sunWind = CampRules.dryingRate(w(true, true, false, 4, false, 0.8));
        assertTrue(sun > shade);
        assertTrue(sunWind > sun);
        assertEquals(1.5 * 1.5, sunWind, 1e-9);
    }

    @Test
    void rainOnAnOpenRackNearlyStopsIt() {
        double rain = CampRules.dryingRate(w(true, true, true, 0, false, 0.8));
        double roofed = CampRules.dryingRate(w(false, true, true, 0, false, 0.8));
        assertEquals(CampRules.RAIN_ON_RACK, rain, 1e-9);
        assertTrue(rain < roofed && roofed < 1.0, "a roof helps, damp air still slows");
    }

    @Test
    void nightIsShade() {
        assertEquals(1.0, CampRules.dryingRate(w(true, false, false, 0, false, 0.8)), 1e-9);
    }

    @Test
    void smokeAndHeatAddUpToTheCap() {
        double best = CampRules.dryingRate(w(true, true, false, 4, true, 2.0));
        assertEquals(CampRules.MAX_RATE, best, 1e-9);
        double cold = CampRules.dryingRate(w(false, true, false, 0, false, 0.0));
        assertEquals(CampRules.COLD_FACTOR, cold, 1e-9);
    }

    @Test
    void openSidesAreClamped() {
        assertEquals(4, w(true, true, false, 9, false, 0.8).openSides());
        assertEquals(0, w(true, true, false, -2, false, 0.8).openSides());
    }

    @Test
    void panEvaporatesInSunStopsInRainBoilsOverFire() {
        double sun = CampRules.evaporationChance(w(true, true, false, 0, false, 0.8));
        double shade = CampRules.evaporationChance(w(false, true, false, 0, false, 0.8));
        assertEquals(CampRules.PAN_SUN_CHANCE, sun, 1e-9);
        assertTrue(shade < sun);
        assertEquals(0.0, CampRules.evaporationChance(w(true, true, true, 4, false, 2.0)), 1e-9);
        assertEquals(CampRules.PAN_BOIL_CHANCE, CampRules.evaporationChance(w(true, true, true, 0, true, 0.8)), 1e-9);
    }

    @Test
    void seawaterLeavesSaltFreshWaterATrace() {
        assertEquals(CampRules.SEAWATER_SALT, CampRules.saltPerPan(true, 0.99));
        assertEquals(1, CampRules.saltPerPan(false, 0.05));
        assertEquals(0, CampRules.saltPerPan(false, 0.5));
    }

    @Test
    void rainOnlyDousesAnUncoveredFire() {
        assertTrue(CampRules.dousesFire(true, true, 0.1));
        assertFalse(CampRules.dousesFire(false, true, 0.0), "a roof keeps the fire");
        assertFalse(CampRules.dousesFire(true, false, 0.0));
        assertFalse(CampRules.dousesFire(true, true, 0.9));
    }

    @Test
    void bowDrillImprovesWithPracticeAndHatesRain() {
        assertEquals(CampRules.BOW_DRILL_BASE, CampRules.bowDrillChance(1, false, true), 1e-9);
        assertTrue(CampRules.bowDrillChance(40, false, true) > CampRules.bowDrillChance(1, false, true));
        assertEquals(CampRules.BOW_DRILL_MAX, CampRules.bowDrillChance(99, false, true), 1e-9);
        assertEquals(0.0, CampRules.bowDrillChance(99, true, true), 1e-9);
        assertEquals(CampRules.BOW_DRILL_BASE * CampRules.DAMP_TINDER, CampRules.bowDrillChance(1, true, false), 1e-9);
    }

    @Test
    void panSaltIsCapped() {
        assertEquals(4, CampRules.addSalt(2, 2));
        assertEquals(CampRules.PAN_SALT_MAX, CampRules.addSalt(5, 2));
    }
}
