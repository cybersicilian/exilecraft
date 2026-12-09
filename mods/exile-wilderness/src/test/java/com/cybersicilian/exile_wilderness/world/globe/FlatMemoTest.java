package com.cybersicilian.exile_wilderness.world.globe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The flat-read memo answers only its own function and column, and ids never repeat (FlatMemo, chunk speed). */
class FlatMemoTest {
    @Test
    void anEntryAnswersOnlyItsOwnIdAndColumn() {
        FlatMemo m = FlatMemo.local();
        long a = FlatMemo.id();
        long b = FlatMemo.id();
        int i = m.index(a, 120, -45);
        assertEquals(0.25, m.put(i, a, 120, -45, 0.25));
        assertTrue(m.has(i, a, 120, -45));
        assertEquals(0.25, m.value(i));
        assertFalse(m.has(i, b, 120, -45), "another function's read");
        assertFalse(m.has(i, a, 121, -45), "another column");
        assertFalse(m.has(i, a, 120, -44), "another column");
    }

    @Test
    void idsAreNeverNoughtOrRepeated() {
        long a = FlatMemo.id();
        long b = FlatMemo.id();
        assertNotEquals(0, a);
        assertNotEquals(a, b);
    }

    @Test
    void aColumnScanStaysInTheMemo() {
        // The aquifer's surface probe: one column, many functions; no two of a chunk's functions on one entry.
        FlatMemo m = FlatMemo.local();
        long first = FlatMemo.id();
        java.util.Set<Integer> used = new java.util.HashSet<>();
        for (long id = first; id < first + 24; id++) {
            used.add(m.index(id, 1000, 2000));
        }
        assertEquals(24, used.size());
    }
}
