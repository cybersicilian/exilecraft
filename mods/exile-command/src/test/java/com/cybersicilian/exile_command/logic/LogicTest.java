package com.cybersicilian.exile_command.logic;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LogicTest {
    @Test
    void formationStartsAtThePointAndNeverRepeatsASlot() {
        List<int[]> slots = Formation.slots(10, 2);
        assertEquals(10, slots.size());
        assertArrayEquals(new int[] {0, 0}, slots.get(0));
        Set<String> seen = new HashSet<>();
        for (int[] s : slots) {
            assertTrue(seen.add(s[0] + "," + s[1]));
            assertEquals(0, s[0] % 2);
            assertTrue(Math.abs(s[0]) <= 4 && Math.abs(s[1]) <= 4, "ten units fit two rings");
        }
        // The four orthogonal neighbours come before the corners.
        for (int i = 1; i <= 4; i++) assertEquals(2, Math.abs(slots.get(i)[0]) + Math.abs(slots.get(i)[1]));
    }

    @Test
    void assignmentMatchesReadingOrder() {
        List<double[]> units = List.of(new double[] {5, 9}, new double[] {0, 0}, new double[] {9, 0});
        List<int[]> slots = List.of(new int[] {0, 2}, new int[] {-2, 0}, new int[] {2, 0});
        int[] a = Formation.assign(units, slots);
        assertEquals(1, a[1], "north-west unit takes the west slot");
        assertEquals(2, a[2]);
        assertEquals(0, a[0], "the southern unit takes the southern slot");
        assertThrows(IllegalArgumentException.class, () -> Formation.assign(units, slots.subList(0, 2)));
    }

    @Test
    void screenRectNormalisesAndTellsClicksFromBoxes() {
        ScreenRect r = ScreenRect.of(50, 40, 10, 20);
        assertTrue(r.contains(30, 30));
        assertFalse(r.contains(5, 30));
        assertFalse(r.isClick(4));
        assertTrue(ScreenRect.of(10, 10, 12, 13).isClick(4));
    }

    @Test
    void elevationIsAboveTheMedianGround() {
        assertEquals(64, Elevation.median(new int[] {64, 63, 65, 90, 64}), "one tall house doesn't count");
        assertEquals(64, Elevation.median(new int[] {63, 65}));
        assertEquals(12, Elevation.above(76, new int[] {64, 64, 64, 120}));
        assertEquals(Elevation.SAMPLES, Elevation.ring().length);
        for (int[] o : Elevation.ring()) assertEquals(Elevation.RING, Math.hypot(o[0], o[1]), 1.0);
    }
}
