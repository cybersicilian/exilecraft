package com.cybersicilian.exile_command.logic;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** The fog's draped sheet (#523): corners take the highest covered top round them, seen and unloaded cells don't count. */
class SightGridTest {
    private static final int FLOOR = -64;

    @Test
    void aCornerTakesTheHighestCoveredTopRoundIt() {
        SightGrid g = new SightGrid(0, 0, 8, 2);
        int a = g.index(2, 2), b = g.index(3, 2), c = g.index(2, 3), d = g.index(3, 3);
        g.setTop(a, 70);
        g.setTop(b, 64);
        g.setTop(c, 66);
        g.setTop(d, 90);
        for (int i : new int[] {a, b, c, d}) g.set(i, SightGrid.HIDDEN);
        assertEquals(90, g.cornerTop(3, 3, FLOOR), "the corner the four cells share");
        assertEquals(70, g.cornerTop(2, 2, FLOOR), "a corner only cell a touches");
        assertEquals(g.gx(d), 3);
        assertEquals(g.gz(d), 3);
    }

    @Test
    void seenAndUnloadedCellsDontRaiseTheSheet() {
        SightGrid g = new SightGrid(0, 0, 8, 2);
        int a = g.index(2, 2), b = g.index(3, 2), c = g.index(2, 3), d = g.index(3, 3);
        g.setTop(a, 70);
        g.set(a, SightGrid.HIDDEN);
        g.setTop(b, 120);
        g.set(b, SightGrid.SEEN);
        g.setTop(c, FLOOR);
        g.set(c, SightGrid.HIDDEN);
        g.setTop(d, 60);                 // not yet tested: still covered
        assertEquals(70, g.cornerTop(3, 3, FLOOR));
        g.set(a, SightGrid.SEEN);
        assertEquals(60, g.cornerTop(3, 3, FLOOR));
        g.set(d, SightGrid.SEEN);
        assertEquals(FLOOR, g.cornerTop(3, 3, FLOOR), "nothing covered round it");
    }
}
