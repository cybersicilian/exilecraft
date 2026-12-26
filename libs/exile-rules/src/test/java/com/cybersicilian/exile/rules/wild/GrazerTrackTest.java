package com.cybersicilian.exile.rules.wild;

import static org.junit.jupiter.api.Assertions.*;
import com.cybersicilian.exile.rules.wild.GrazerTrack.From;
import com.cybersicilian.exile.rules.wild.GrazerTrack.Window;
import org.junit.jupiter.api.Test;

class GrazerTrackTest {
    @Test
    void twilightWrapsButEvidenceDoesNot() {
        assertEquals(Window.DAWN, Window.at(-1));
        for (long tick : new long[]{0, 1_000, 22_500, 24_000}) assertEquals(Window.DAWN, Window.at(tick));
        for (long tick : new long[]{11_500, 13_500}) assertEquals(Window.DUSK, Window.at(tick));
        for (long tick : new long[]{1_001, 11_499, 13_501, 22_499}) assertEquals(Window.CLOSED, Window.at(tick));
        GrazerTrack track = new GrazerTrack(23_500, From.EAST);
        assertTrue(track.readable(23_500));
        assertTrue(track.readable(23_500 + GrazerTrack.LIFETIME - 1));
        assertFalse(track.readable(23_499));
        assertFalse(track.readable(23_500 + GrazerTrack.LIFETIME));
        assertFalse(new GrazerTrack(6_000, From.HERE).readable(6_001));
        assertFalse(new GrazerTrack(0, From.HERE).readable(Long.MIN_VALUE));
    }

    @Test
    void readTheApproachRatherThanTheDestination() {
        assertEquals(From.NORTH, From.offset(1, -5));
        assertEquals(From.SOUTH, From.offset(-2, 3));
        assertEquals(From.WEST, From.offset(-7, 1));
        assertEquals(From.EAST, From.offset(8, -1));
        assertEquals(From.HERE, From.offset(0, 0));
    }
}
