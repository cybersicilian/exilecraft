package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CraftGridTest {
    @Test
    void startsAtTwoByTwoAndGrowsByNeighbours() {
        CraftGrid g = new CraftGrid(3);
        assertEquals(4, g.size());
        assertEquals(2, g.ring());
        assertFalse(g.canBuy(2, 2), "the corner touches no owned cell yet");
        assertTrue(g.buy(0, 2));
        assertTrue(g.buy(1, 2));
        assertTrue(g.buy(2, 2) || g.buy(2, 1));
        assertFalse(g.canBuy(0, 3), "ring 4 is past a stump's cap");
    }

    @Test
    void backpackGridIsTwoByTwoThenFourByFour() {
        CraftGrid made = CraftGrid.square(CraftGrid.backpackRing(false));
        assertEquals(4, made.size());
        assertTrue(made.fits(new String[]{"PP", "PP"}), "a crafting-table shape fits as made");
        assertFalse(made.fits(new String[]{"PPP"}));
        assertTrue(made.buyable().isEmpty(), "the backpack's grid buys no cells");

        CraftGrid upgraded = CraftGrid.square(CraftGrid.backpackRing(true));
        assertEquals(16, upgraded.size());
        assertEquals(4, upgraded.ring());
        assertTrue(upgraded.fits(new String[]{"PPP", "P P", "PPP"}));
        assertTrue(upgraded.fits(new String[]{"PPPP", "P  P", "P  P", "PPPP"}));
        assertFalse(upgraded.fits(new String[]{"PPPPP"}));
        assertTrue(upgraded.buyable().isEmpty());
    }

    @Test
    void playerGridIsOneCell() {
        CraftGrid g = new CraftGrid(1);
        assertEquals(1, g.size());
        assertTrue(g.fits(new String[]{"L"}));
        assertFalse(g.fits(new String[]{"PP"}));
        assertTrue(g.buyable().isEmpty());
    }

    @Test
    void theCellsYouBuyDecideTheShapes() {
        CraftGrid row = new CraftGrid(3);
        row.buy(0, 2); // a third column on top: 3 wide in row 0
        assertFalse(row.fits(new String[]{"III", " S ", " S "}), "the pickaxe needs a third row");
        assertTrue(row.fits(new String[]{"PPP"}));
        CraftGrid col = new CraftGrid(3);
        col.buy(2, 0);
        assertFalse(col.fits(new String[]{"PPP"}));
        assertTrue(col.fits(new String[]{"P", "P", "P"}));
    }

    @Test
    void mirroredShapesFit() {
        CraftGrid g = new CraftGrid(3);
        g.buy(2, 1); // an L: rows 0-1 full, plus (2,1)
        String[] hook = {"XX", "X ", "X "};
        assertTrue(g.fits(new String[]{"XX", " X", " X"}) || g.fits(hook));
        assertNotNull(g.fit(new String[]{"XX", "XX", " X"}));
    }

    @Test
    void placeLaysShapesOnOwnedCells() {
        CraftGrid g = new CraftGrid(3);
        assertNull(g.place(new String[]{"PPP"}), "too wide for the starting 2x2");
        java.util.List<int[]> table = g.place(new String[]{"PP", "PP"});
        assertEquals(4, table.size());
        for (int[] cell : table) assertTrue(g.owns(cell[0], cell[1]));
        g.buy(2, 0);
        g.buy(2, 1); // rows 0-2 in columns 0-1
        java.util.List<int[]> stick = g.place(new String[]{"P", "P"});
        assertArrayEquals(new int[]{0, 0}, stick.get(0));
        assertArrayEquals(new int[]{1, 0}, stick.get(1));
        java.util.List<int[]> hoe = g.place(new String[]{"XX", " S", " S"});
        assertEquals(4, hoe.size());
        for (int[] cell : hoe) assertTrue(g.owns(cell[0], cell[1]));
    }

    @Test
    void placeMirrorsWhenOnlyTheMirrorFits() {
        CraftGrid g = new CraftGrid(3);
        g.buy(2, 0); // the L sits on the left, so "X " / "X " / " X" (foot right) can't fit, its mirror can
        java.util.List<int[]> cells = g.place(new String[]{"XX", " X", " X"});
        assertNotNull(cells);
        for (int[] cell : cells) assertTrue(g.owns(cell[0], cell[1]), "every slot on an owned cell");
        assertArrayEquals(new int[]{1, 0}, cells.get(2), "the stem lands in column 0, mirrored");
    }

    @Test
    void ownedCellsAndStart() {
        CraftGrid g = new CraftGrid(3);
        assertEquals(4, g.ownedCells().size());
        assertEquals(g.bits(), CraftGrid.startBits(3));
        assertEquals(1, Long.bitCount(CraftGrid.startBits(1)));
    }

    @Test
    void ringsHoldOddCounts() {
        int total = 0;
        for (int n = 1; n <= 6; n++) total += CraftGrid.cellsInRing(n);
        assertEquals(36, total);
        assertEquals(3, CraftGrid.ringOf(2, 0));
        assertEquals(6, CraftGrid.ringOf(0, 5));
    }

    @Test
    void eachBuiltRingCanBeInlaidFromThePreviousOne() {
        for (int cap = 3; cap <= CraftGrid.MAX; cap++) {
            CraftGrid grid = new CraftGrid(cap);
            for (int row = 0; row < cap; row++) {
                for (int col = 0; col < cap; col++) {
                    if (!grid.owns(row, col)) assertTrue(grid.buy(row, col));
                }
            }
            assertEquals(cap * cap, grid.size());
            assertFalse(grid.buy(cap, 0));
            assertTrue(grid.fits(new String[] {"x".repeat(cap)}));
        }
    }
}
