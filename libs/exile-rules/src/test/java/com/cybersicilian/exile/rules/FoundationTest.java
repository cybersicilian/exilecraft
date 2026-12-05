package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FoundationTest {
    @Test
    void aFoundationAheadSpeedsLearningUpToAQuarter() {
        assertEquals(1.0, Foundation.factor(30, 30));
        assertEquals(1.125, Foundation.factor(10, 35), 1e-9, "half the full gap, half the boost");
        assertEquals(1.25, Foundation.factor(1, 99), 1e-9);
        assertEquals(1.25, Foundation.factor(40, 90), 1e-9, "a gap of 50 gives it all");
    }

    @Test
    void aSkillFarAheadOfItsFoundationSlowsSoftlyNeverStops() {
        assertEquals(1.0, Foundation.factor(21, 1), "twenty levels ahead is free");
        assertEquals(0.75, Foundation.factor(31, 1), 1e-9);
        assertEquals(0.5, Foundation.factor(41, 1), 1e-9, "forty levels past its foundation, half speed");
        assertEquals(Foundation.BRAKE_FLOOR, Foundation.factor(51, 1), 1e-9);
        assertEquals(Foundation.BRAKE_FLOOR, Foundation.factor(99, 1), 1e-9, "still trains, slowly");
        double last = 2;
        for (int l = 1; l <= 99; l++) {
            double f = Foundation.factor(l, 30);
            assertTrue(f <= last, "falls smoothly as the skill climbs: " + l);
            last = f;
        }
    }

    @Test
    void progressReadsTheLinkAndALegendaryFoundationCountsAs99() {
        Skill base = Skill.of("test_found_base", Skill.Area.ODD);
        Skill built = Skill.of("test_found_built", Skill.Area.ODD).foundation(base);
        assertSame(base, built.foundation().orElseThrow());
        assertThrows(IllegalArgumentException.class, () -> base.foundation(base));
        Progress p = new Progress();
        assertEquals(1.0, Foundation.factor(p, base), "no foundation, no change");
        p.addXp(built, XpCurve.xpForLevel(41));
        assertEquals(0.5, Foundation.factor(p, built), 1e-9);
        p.restoreLegendary(base, 1);
        assertEquals(1.25, Foundation.factor(p, built), 1e-9, "a Legendary foundation counts as 99, so it is far ahead");
        built.foundation(null);
        assertTrue(built.foundation().isEmpty());
    }
}
