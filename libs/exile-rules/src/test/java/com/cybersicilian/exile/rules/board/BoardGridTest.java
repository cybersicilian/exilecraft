package com.cybersicilian.exile.rules.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class BoardGridTest {
    private final BoardGrid grid = new BoardGrid(6, 5, 3, 14, 11);

    @Test
    void pointsFallOnTheirPlaceAndNowhereOffTheGrid() {
        assertEquals(0, grid.place(3, 14));
        assertEquals(5, grid.place(68.9f, 14));
        assertEquals(29, grid.place(68.9f, 68.9f));
        assertEquals(-1, grid.place(2.9f, 14));
        assertEquals(-1, grid.place(3, 13.9f));
        assertEquals(-1, grid.place(69, 14));
        assertEquals(-1, grid.place(3, 69));
        for (int i = 0; i < grid.shown(); i++) assertEquals(i, grid.place(grid.x(i) + 5, grid.y(i) + 5));
    }

    @Test
    void anEmptyPlaceHoldsNoEntry() {
        assertEquals(1, grid.entry(15, 15, 0, 2));
        assertEquals(-1, grid.entry(26, 15, 0, 2));
        assertEquals(-1, grid.entry(0, 0, 0, 2));
        assertEquals(7, grid.entry(15, 15, 1, 40));
    }

    @Test
    void scrollingStopsAtBothEnds() {
        assertEquals(0, grid.maxScroll(0));
        assertEquals(0, grid.maxScroll(30));
        assertEquals(1, grid.maxScroll(31));
        assertEquals(15, grid.maxScroll(120));
        assertEquals(0, grid.scrolled(0, -1, 120));
        assertEquals(15, grid.scrolled(15, 1, 120));
        assertEquals(1, grid.scrolled(4, 0, 36));
    }

    @Test
    void aBoardHasPlaces() {
        assertThrows(IllegalArgumentException.class, () -> new BoardGrid(0, 5, 0, 0, 1));
    }
}
