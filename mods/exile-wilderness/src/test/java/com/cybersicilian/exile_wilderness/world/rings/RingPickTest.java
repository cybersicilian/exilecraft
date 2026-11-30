package com.cybersicilian.exile_wilderness.world.rings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class RingPickTest {
    @Test
    void beyondTheLastRingCountsAsTheLast() {
        assertEquals(4, RingPick.clamp(5, 5));
        assertEquals(2, RingPick.clamp(2, 5));
        assertEquals(0, RingPick.clamp(-1, 5));
    }

    @Test
    void aRingMatchesOnlyItsOwnPools() {
        List<String> inner = List.of("wake", "settling");
        assertTrue(RingPick.in(inner, "settling", true));
        assertFalse(RingPick.in(inner, "frontier", true));
        assertTrue(RingPick.in(List.of("frontier"), "frontier", false));
    }

    @Test
    void noLayoutRollsOnlyThePoolsMarkedForIt() {
        assertTrue(RingPick.in(List.of("wake"), null, true));
        assertFalse(RingPick.in(List.of("outlands"), null, false));
    }

    @Test
    void aRingFloorAllowsItsRingAndOutward() {
        assertFalse(RingPick.atOrBeyond(0, 2));
        assertFalse(RingPick.atOrBeyond(1, 2));
        assertTrue(RingPick.atOrBeyond(2, 2));
        assertTrue(RingPick.atOrBeyond(4, 2));
    }
}
