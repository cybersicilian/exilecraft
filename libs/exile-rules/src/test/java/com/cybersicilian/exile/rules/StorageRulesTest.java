package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class StorageRulesTest {
    @Test
    void actZeroIsHotbarPlusTheRowAboveIt() {
        assertEquals(18, Inventory.openSlots(Inventory.START_ROWS));
        for (int s = 0; s < 9; s++) assertTrue(Inventory.isOpen(s, 1), "hotbar " + s);
        for (int s = 27; s < 36; s++) assertTrue(Inventory.isOpen(s, 1), "row above hotbar " + s);
        for (int s = 9; s < 27; s++) assertFalse(Inventory.isOpen(s, 1), "locked " + s);
        assertArrayEquals(java.util.stream.IntStream.range(9, 27).toArray(), Inventory.lockedSlots(1));
    }

    @Test
    void rowsOpenUpwardAndArmourIsNeverLocked() {
        assertTrue(Inventory.isOpen(18, 2));
        assertFalse(Inventory.isOpen(17, 2));
        assertEquals(0, Inventory.lockedSlots(3).length);
        assertEquals(27, Inventory.lockedSlots(0).length);
        for (int s = 36; s <= 40; s++) assertTrue(Inventory.isOpen(s, 0));
        assertEquals(3, Inventory.clampRows(9));
        assertEquals(0, Inventory.clampRows(-1));
    }

    @Test
    void ownEighteenPlusEachPackTierMeetsTheSteps() {
        int[] packs = {0, 9, 18, 27, 36};
        for (int i = 0; i < packs.length; i++)
            assertEquals(Inventory.STEP_SLOTS[i], Inventory.carried(Inventory.START_ROWS, packs[i]), "step " + i);
        assertEquals(36, Inventory.slotsForAct(Inventory.STEP_ACT[2]));
        assertEquals(36, Inventory.slotsForAct(6));
    }

    @Test
    void crateHoldsAQuarterOfTheActualStack() {
        assertEquals(64, Stockpiles.crateCapacity(256));
        assertEquals(16, Stockpiles.crateCapacity(64));
        assertEquals(4, Stockpiles.crateCapacity(16));
        assertEquals(2, Stockpiles.crateCapacity(10));
        assertEquals(1, Stockpiles.crateCapacity(1));
    }

    @Test
    void stockpileSizeFollowsConstruction() {
        assertEquals(new Stockpiles.Size(0, 5, 2), Stockpiles.sizeFor(Stockpiles.DEFAULT_SIZES, 0));
        assertEquals(3, Stockpiles.sizeFor(Stockpiles.DEFAULT_SIZES, 7).maxHeight());
        assertEquals(5, Stockpiles.sizeFor(List.of(), 0).maxSide());
        assertEquals(5, Stockpiles.sizeFor(List.of(new Stockpiles.Size(10, 9, 9), new Stockpiles.Size(3, 5, 2)), 1).maxSide());
    }

    @Test
    void stakesMustShareAHeightAndFit() {
        Stockpiles.Size s = Stockpiles.sizeFor(Stockpiles.DEFAULT_SIZES, 0);
        assertTrue(Stockpiles.fits(new Pos(0, 64, 0), new Pos(4, 64, 4), s));
        assertTrue(Stockpiles.fits(new Pos(0, 64, 0), new Pos(0, 64, 3), s));
        assertFalse(Stockpiles.fits(new Pos(0, 64, 0), new Pos(5, 64, 0), s));
        assertFalse(Stockpiles.fits(new Pos(0, 64, 0), new Pos(2, 65, 2), s));
        assertFalse(Stockpiles.fits(new Pos(1, 64, 1), new Pos(1, 64, 1), s));
    }

    @Test
    void areaSkipsStakesAndFillsBottomFirst() {
        Stockpiles.Area a = Stockpiles.Area.between(new Pos(2, 64, 2), new Pos(0, 64, 0), 2);
        assertEquals(3 * 3 * 2 - 2, a.capacity());
        assertFalse(a.holds(0, 64, 0));
        assertTrue(a.holds(0, 65, 0));
        assertFalse(a.holds(0, 66, 0));
        List<Pos> cells = a.cellsIn(new Pos(-10, 0, -10), new Pos(10, 255, 10));
        assertEquals(a.capacity(), cells.size());
        assertEquals(64, cells.get(0).y());
        assertEquals(65, cells.get(cells.size() - 1).y());
        assertTrue(a.touches(new Pos(2, 60, 2), new Pos(6, 64, 6)));
        assertFalse(a.touches(new Pos(3, 60, 3), new Pos(6, 70, 6)));
        assertEquals(1, a.cellsIn(new Pos(2, 65, 2), new Pos(9, 99, 9)).size());
    }

    @Test
    void craftRadiusGrowsWithTheActs() {
        assertEquals(4, Stockpiles.craftRadius(0));
        assertEquals(6, Stockpiles.craftRadius(2));
        assertEquals(10, Stockpiles.craftRadius(5));
    }

    @Test
    void stakesStandOutsideTheGroundTheyMark() {
        Stockpiles.Size s = new Stockpiles.Size(0, 3, 2);
        assertTrue(Stockpiles.fitsOutside(new Pos(0, 64, 0), new Pos(4, 64, 4), s));
        assertTrue(Stockpiles.fitsOutside(new Pos(0, 64, 0), new Pos(2, 64, 2), s));
        assertFalse(Stockpiles.fitsOutside(new Pos(0, 64, 0), new Pos(5, 64, 2), s));
        assertFalse(Stockpiles.fitsOutside(new Pos(0, 64, 0), new Pos(1, 64, 3), s));
        assertFalse(Stockpiles.fitsOutside(new Pos(0, 64, 0), new Pos(3, 65, 3), s));
        Stockpiles.Area a = Stockpiles.Area.inside(new Pos(4, 64, 0), new Pos(0, 64, 4), 2);
        assertTrue(a.stakesOutside());
        assertEquals(1, a.minX());
        assertEquals(3, a.maxZ());
        assertEquals(3 * 3 * 2, a.capacity());
        assertTrue(a.holds(1, 64, 1));
        assertFalse(a.holds(0, 64, 0));
        assertEquals(1, a.withHeight(1).height());
        assertFalse(Stockpiles.Area.between(new Pos(0, 64, 0), new Pos(2, 64, 2), 2).stakesOutside());
    }

    @Test
    void heightFollowsTheLowestCeiling() {
        boolean T = true, F = false;
        // Open sky: the cap.
        assertEquals(3, Stockpiles.liveHeight(3, new boolean[][] {{F, F, F}, {T, T, F}}));
        // A full stack is stored, not a roof.
        assertEquals(3, Stockpiles.liveHeight(3, new boolean[][] {{T, T, T}}));
        // A block hanging over air is a roof: the pile is as high as the space under the lowest one.
        assertEquals(2, Stockpiles.liveHeight(3, new boolean[][] {{F, F, T}, {T, F, F}}));
        assertEquals(1, Stockpiles.liveHeight(3, new boolean[][] {{T, T, F}, {F, T, F}}));
        // A roof above a stack: the stack is stored, the space stops at the roof.
        assertEquals(2, Stockpiles.clearance(new boolean[] {T, F, T}, 3));
        assertEquals(3, Stockpiles.clearance(new boolean[] {T, T}, 3));
        // Never below 1.
        assertEquals(1, Stockpiles.liveHeight(0, new boolean[][] {{F}}));
        // Shrinking from 3 to 1 leaves the second and third blocks of a 3-stack, and the second of a 2-stack.
        assertEquals(3, Stockpiles.orphaned(new boolean[][] {{T, T, T}, {T, T, F}, {F, T, F}}, 3, 1));
        assertEquals(0, Stockpiles.orphaned(new boolean[][] {{T, T, T}}, 3, 3));
    }
}
