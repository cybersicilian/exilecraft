package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EnclosureTest {
    /** A 40 by 40 plan with a square ring of {@code what} from 10 to {@code to}. */
    private static byte[][] ring(int to, byte what) {
        byte[][] p = new byte[40][40];
        for (int i = 10; i <= to; i++) p[10][i] = p[to][i] = p[i][10] = p[i][to] = what;
        return p;
    }

    @Test
    void aWalledYardCountsWithItsGateOpen() {
        byte[][] yard = ring(28, Enclosure.WALL);
        for (int i = 17; i < 17 + Enclosure.GAP; i++) yard[10][i] = Enclosure.OPEN;
        assertTrue(Enclosure.within(yard, 19, 19));
        assertFalse(Enclosure.within(yard, 3, 3), "outside the wall");
        assertFalse(Enclosure.within(yard, 10, 18), "in the gate itself");
    }

    @Test
    void aBrokenWallIsOpenGround() {
        byte[][] ruin = ring(28, Enclosure.WALL);
        for (int i = 14; i < 14 + Enclosure.GAP + 1; i++) ruin[10][i] = Enclosure.OPEN;
        assertFalse(Enclosure.within(ruin, 19, 19));
    }

    @Test
    void aHutAndAHollowAreNot() {
        assertFalse(Enclosure.within(ring(16, Enclosure.WALL), 13, 13), "25 blocks of floor");
        assertFalse(Enclosure.within(ring(28, Enclosure.NATURAL), 19, 19), "a dell in the hills");
    }

    @Test
    void aWallAgainstACliffCounts() {
        byte[][] p = ring(28, Enclosure.WALL);
        for (int i = 10; i <= 28; i++) p[28][i] = Enclosure.NATURAL;
        assertTrue(Enclosure.within(p, 19, 19));
    }
}
