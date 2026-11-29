package com.cybersicilian.exile_legends.memorial;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class MemorialCycleTest {
    @Test
    void cyclesAndWraps() {
        List<Long> ids = List.of(4L, 9L, 2L);
        assertEquals(4L, MemorialCycle.next(ids, 0));
        assertEquals(9L, MemorialCycle.next(ids, 4));
        assertEquals(2L, MemorialCycle.next(ids, 9));
        assertEquals(4L, MemorialCycle.next(ids, 2));
        assertEquals(4L, MemorialCycle.next(ids, 77), "a stale choice starts over");
        assertEquals(0L, MemorialCycle.next(List.of(), 4));
        assertEquals(2, MemorialCycle.position(ids, 9));
    }

    @Test
    void carvesOnlyAShownChoiceStillOnOffer() {
        List<Long> ids = List.of(4L, 9L);
        assertTrue(MemorialCycle.canCarve(ids, 9));
        assertFalse(MemorialCycle.canCarve(ids, 0));
        assertFalse(MemorialCycle.canCarve(ids, 3));
    }
}
