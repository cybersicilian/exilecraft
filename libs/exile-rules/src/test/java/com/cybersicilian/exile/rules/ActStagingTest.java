package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ActStagingTest {
    @Test
    void fogWidensEveryActUntilItIsVanillas() {
        for (int act = 1; act <= 5; act++) assertTrue(ActStaging.fogFraction(act) > ActStaging.fogFraction(act - 1), "act " + act);
        assertEquals(1.0, ActStaging.fogFraction(5));
        assertEquals(1.0, ActStaging.fogFraction(10));
        assertEquals(ActStaging.fogFraction(0), ActStaging.fogFraction(-3), "no act below 0");
        assertTrue(ActStaging.fogFraction(0) >= 0.5, "Act 0 still sees over half its render distance");
    }
}
