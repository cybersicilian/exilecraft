package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Personal inventory space, handwork timing and the accessory pool. */
class CarryRoomTest {
    @Test
    void pocketsOpenOwnRowsUpToThree() {
        assertEquals(1, Inventory.openRows(0));
        assertEquals(2, Inventory.openRows(1));
        assertEquals(3, Inventory.openRows(2));
        assertEquals(3, Inventory.openRows(5), "never past vanilla's three main rows");
        assertEquals(1, Inventory.openRows(-1));
        assertTrue(Inventory.isOpen(18, Inventory.openRows(1)), "the second row from the hotbar opens next");
        assertFalse(Inventory.isOpen(9, Inventory.openRows(1)));
    }

    @Test
    void practiceChangesTimeForEveryShapeAndNeverRemovesTheLastTick() {
        assertEquals(3, CraftGrid.HAND_MAX);
        for (int n = 1; n <= CraftGrid.HAND_MAX * CraftGrid.HAND_MAX; n++) {
            int start = CraftGrid.handTicks(n);
            int joinery = CraftGrid.handTicks(n, 2);
            int fine = CraftGrid.handTicks(n, 3);
            assertEquals(start, CraftGrid.handTicks(n, Integer.MIN_VALUE));
            assertEquals(start - 2 * n, joinery);
            assertEquals(joinery - n, fine);
            assertEquals(CraftGrid.HAND_BASE_TICKS + n, fine);
            assertEquals(fine, CraftGrid.handTicks(n, Integer.MAX_VALUE));
        }
    }

    @Test
    void accessoryPoolShowsItsFullSize() {
        assertEquals(Accessories.POOL_MAX, Accessories.poolShown(Accessories.POOL_START));
        assertEquals(8, Accessories.poolShown(8), "more than the pool's max shows them all");
    }

    @Test
    void handCraftingTakesLongerWithMoreIngredients() {
        assertEquals(10, CraftGrid.handTicks(1));
        assertEquals(42, CraftGrid.handTicks(9));
        assertEquals(CraftGrid.handTicks(1), CraftGrid.handTicks(0), "a recipe always takes at least a moment");
        assertTrue(CraftGrid.handTicks(4) < CraftGrid.handTicks(5));
    }
}
