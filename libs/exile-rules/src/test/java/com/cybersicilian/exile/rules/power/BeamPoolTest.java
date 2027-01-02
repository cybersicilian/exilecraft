package com.cybersicilian.exile.rules.power;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BeamPoolTest {
    @Test
    void twoInsertionsShareEveryUnitAcrossThreeOutputs() {
        var pool = new BeamPool<String>();
        var outputs = List.of("moon", "end", "home");
        var received = new HashMap<String, Long>();
        for (int tick = 0; tick < 3; tick++) {
            assertTrue(pool.offer("north", 500));
            assertTrue(pool.offer("south", 501));
            pool.distribute(outputs, (end, share) -> received.merge(end, share, Long::sum));
        }
        assertEquals(Map.of("moon", 1001L, "end", 1001L, "home", 1001L), received);
    }

    @Test
    void changingAddressWithdrawsOnlyThatInsertionAndMissedLightExpires() {
        var pool = new BeamPool<String>();
        pool.offer("north", 10);
        pool.offer("north", 20);
        pool.offer("south", 40);
        pool.withdraw("north");
        var received = new HashMap<String, Long>();
        pool.distribute(List.of("moon", "home"), received::put);
        assertEquals(Map.of("moon", 20L, "home", 20L), received);
        pool.offer("south", 80);
        pool.distribute(List.of(), received::put);
        pool.distribute(List.of("end"), received::put);
        assertFalse(received.containsKey("end"));
    }

    @Test
    void noNegativeOrOverflowingPulses() {
        var pool = new BeamPool<String>();
        assertFalse(pool.offer("north", -1));
        assertTrue(pool.offer("north", Long.MAX_VALUE));
        assertFalse(pool.offer("south", 1));
        pool.distribute(List.of("moon"), (end, share) -> assertEquals(Long.MAX_VALUE, share));
    }
}

