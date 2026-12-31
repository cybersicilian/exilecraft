package com.cybersicilian.exile_core.compat.ae2;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class PackedGridTest {
    @Test void fullGridConsumesExactlyOneBatch() {
        var grid = new PackedGrid<>(Collections.nCopies(36, "scale"), 9, key -> 64);
        assertEquals(List.of(new PackedGrid.Slot<>("scale", 36, 0)), grid.bill());
        assertTrue(grid.matches(0, "scale", 36));
        assertFalse(grid.matches(0, "scale", 35));
        assertFalse(grid.matches(0, "scale", 37));
        assertFalse(grid.matches(0, "other", 36));
        assertFalse(grid.matches(1, "scale", 36));
    }

    @Test void gapsAndStackLimitsSurvivePacking() {
        var cells = Arrays.asList(null, "a", "b", "a", null, "b", "a", "c", null, null, "c", null);
        var grid = new PackedGrid<>(cells, 9, key -> key.equals("c") ? 1 : 2);
        assertEquals(List.of(new PackedGrid.Slot<>("a", 2, 1), new PackedGrid.Slot<>("b", 2, 2),
                new PackedGrid.Slot<>("a", 1, 6), new PackedGrid.Slot<>("c", 1, 7),
                new PackedGrid.Slot<>("c", 1, 10)), grid.bill());
        for (int i = 0; i < cells.size(); i++) {
            assertEquals(cells.get(i), grid.slot(i) < 0 ? null : grid.bill().get(grid.slot(i)).key());
        }
    }

    @Test void refuseOverflowAndEmptyPatterns() {
        var keys = List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
        assertEquals(9, new PackedGrid<>(keys.subList(0, 9), 9, key -> 64).bill().size());
        assertThrows(IllegalArgumentException.class, () -> new PackedGrid<>(keys, 9, key -> 64));
        assertThrows(IllegalArgumentException.class, () -> new PackedGrid<>(Collections.nCopies(10, "tool"), 9, key -> 1));
        assertThrows(IllegalArgumentException.class, () -> new PackedGrid<>(Collections.nCopies(16, null), 9, key -> 64));
    }
}
