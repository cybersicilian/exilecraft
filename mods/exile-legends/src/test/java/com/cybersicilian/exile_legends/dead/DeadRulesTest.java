package com.cybersicilian.exile_legends.dead;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DeadRulesTest {
    @Test
    void theUnburiedGrowRestlessAfterTheGraceDays() {
        UUID town = UUID.randomUUID();
        Departed d = new Departed(UUID.randomUUID(), town, "Mara Reed", 10, "of a fever");
        assertFalse(DeadRules.restless(d, 13));
        assertTrue(DeadRules.onTime(d, 13));
        assertTrue(DeadRules.restless(d, 14));
        assertFalse(DeadRules.onTime(d, 14));
        assertEquals(-DeadRules.SHADE_PENALTY, DeadRules.shadePenalty(List.of(d), town, 14), 1e-9);
        assertEquals(0, DeadRules.shadePenalty(List.of(d), UUID.randomUUID(), 14), 1e-9);
        d.buriedDay = 15;
        assertFalse(DeadRules.restless(d, 16));
        assertEquals(0, DeadRules.shadePenalty(List.of(d), town, 16), 1e-9);
    }

    @Test
    void shadesComeOnlyAtNightToATownWithSomeoneInIt() {
        Departed d = new Departed(UUID.randomUUID(), UUID.randomUUID(), "Tobin", 0, "drowned");
        assertTrue(DeadRules.maySpawnShade(d, 5, true, false, true));
        assertFalse(DeadRules.maySpawnShade(d, 5, false, false, true), "never by day");
        assertFalse(DeadRules.maySpawnShade(d, 5, true, true, true), "one shade per person");
        assertFalse(DeadRules.maySpawnShade(d, 5, true, false, false), "not to an empty town");
        assertFalse(DeadRules.maySpawnShade(d, 2, true, false, true), "not within the grace days");
    }

    @Test
    void theRisenAreNotRestlessUntilTheyFall() {
        Departed d = new Departed(UUID.randomUUID(), UUID.randomUUID(), "Ansel", 10, "by a zombie");
        d.risen = true;
        assertFalse(DeadRules.restless(d, 40), "walking");
        d.risen = false;
        d.fellDay = 40;
        assertTrue(DeadRules.onTime(d, 43));
        assertFalse(DeadRules.restless(d, 43));
        assertTrue(DeadRules.restless(d, 44));
    }
}
