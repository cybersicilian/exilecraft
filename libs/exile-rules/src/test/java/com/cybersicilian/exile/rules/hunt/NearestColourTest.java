package com.cybersicilian.exile.rules.hunt;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class NearestColourTest {
    /** White, red, green, blue, black. */
    static final int[] PALETTE = {0xF9FFFE, 0xB02E26, 0x5E7C16, 0x3C44AA, 0x1D1D21};

    @Test
    void snapsToTheNearestDye() {
        assertEquals(1, NearestColour.nearest(0xC03020, PALETTE, -1));
        assertEquals(3, NearestColour.nearest(0x2040C0, PALETTE, -1));
        assertEquals(4, NearestColour.nearest(0x000000, PALETTE, -1));
        // A zombie egg's teal field (0x00AFAF) is nearer blue than green or white in this palette.
        assertEquals(3, NearestColour.nearest(0x00AFAF, PALETTE, -1));
    }

    @Test
    void skipsTheFieldSoTheChargeStandsOut() {
        assertEquals(1, NearestColour.nearest(0xB02E26, PALETTE, -1));
        assertNotEquals(1, NearestColour.nearest(0xB02E26, PALETTE, 1));
        assertEquals(-1, NearestColour.nearest(0x123456, new int[0], -1));
    }
}
