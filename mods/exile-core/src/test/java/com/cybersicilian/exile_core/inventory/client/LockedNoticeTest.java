package com.cybersicilian.exile_core.inventory.client;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class LockedNoticeTest {
    @Test void resultAndNoticeExcludeTheirSurroundings() {
        for (int y = 0; y < 54; y++) for (int x = 0; x < 19; x++)
            assertEquals(x < 18 && y >= 18 && y < 36, InventoryControls.lockedHit(x,y,0,0));
        assertTrue(InventoryControls.lockedHit(-1,4,0,0));
        assertFalse(InventoryControls.lockedHit(-1,-1,0,0));
    }
}
