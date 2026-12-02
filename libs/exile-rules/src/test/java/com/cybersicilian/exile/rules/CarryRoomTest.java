package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** The room perks grant (2026-11-29): own rows from pockets, own-grid rings from carpentry, the accessory pool shown. */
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
    void carpentryOpensYourOwnGridAndGrowsItToThreeByThree() {
        assertEquals(0, CraftGrid.handRing(0), "no grid of your own until a perk opens it");
        assertEquals(2, CraftGrid.handRing(2), "Joinery");
        assertEquals(3, CraftGrid.handRing(3), "and Fine Work");
        assertEquals(CraftGrid.HAND_MAX, CraftGrid.handRing(9));
        assertEquals(3, CraftGrid.ringOf(2, 0), "the 3x3's bottom row is ring 3");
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
