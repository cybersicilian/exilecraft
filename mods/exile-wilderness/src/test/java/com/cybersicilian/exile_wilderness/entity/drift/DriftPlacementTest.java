package com.cybersicilian.exile_wilderness.entity.drift;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class DriftPlacementTest {
    @Test void checksWholeVolumeAndRejectsUnknownOrUnsafeColumns() {
        int[] calls = {0};
        DriftPlacement.WaterVolume clear = (x1, y1, z1, x2, y2, z2) -> {
            calls[0]++;
            assertArrayEquals(new int[] {-5, -153, -5, 5, -143, 5}, new int[] {x1, y1, z1, x2, y2, z2});
            return true;
        };
        assertTrue(DriftPlacement.canPlace(0, -150, 0, -300, .5, clear));
        assertEquals(1, calls[0]);
        assertFalse(DriftPlacement.canPlace(0, -150, 0, Double.NaN, 1, clear));
        assertFalse(DriftPlacement.canPlace(0, -150, 0, -217, 1, clear));
        assertFalse(DriftPlacement.canPlace(0, -38, 0, -300, 1, clear));
        assertFalse(DriftPlacement.canPlace(0, -150, 0, -300, .49, clear));
        assertFalse(DriftPlacement.canPlace(Integer.MAX_VALUE, -150, 0, -300, 1, clear));
        assertFalse(DriftPlacement.canPlace(0, -150, 0, -300, 1, (a,b,c,d,e,f) -> false));
        assertEquals(1, calls[0]);
    }
}
