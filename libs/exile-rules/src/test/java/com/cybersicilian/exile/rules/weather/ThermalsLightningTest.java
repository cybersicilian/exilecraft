package com.cybersicilian.exile.rules.weather;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.weather.Lightning.Outcome;
import org.junit.jupiter.api.Test;

/** Two climate hooks (#876): thermals over heat lift gliders; storms seek exposed metal unless a rod draws them. */
class ThermalsLightningTest {
    @Test
    void thermalsFadeWithHeight() {
        assertEquals(Thermals.MAX_LIFT, Thermals.lift(1), 1e-9);
        assertTrue(Thermals.lift(10) < Thermals.lift(2));
        assertTrue(Thermals.lift(Thermals.RANGE) > 0);
        assertEquals(0, Thermals.lift(Thermals.RANGE + 1));
        assertEquals(0, Thermals.lift(0), "no lift inside the fire");
    }

    @Test
    void lightningSeeksExposedMetal() {
        assertEquals(0, Lightning.chance(4, false, true), "no storm");
        assertEquals(0, Lightning.chance(4, true, false), "under a roof");
        assertEquals(0, Lightning.chance(0, true, true), "no metal");
        assertTrue(Lightning.chance(4, true, true) > Lightning.chance(1, true, true));
        assertEquals(Lightning.MAX_CHANCE, Lightning.chance(100, true, true), 1e-9);
    }

    @Test
    void aRodDrawsTheStrike() {
        assertEquals(Outcome.STRUCK, Lightning.check(4, true, true, false, 0.0));
        assertEquals(Outcome.DRAWN, Lightning.check(4, true, true, true, 0.0));
        assertEquals(Outcome.NONE, Lightning.check(4, true, true, false, 0.99));
    }
}
