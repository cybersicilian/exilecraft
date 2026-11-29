package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class LandfillTest {
    @Test
    void takesWhatFitsAndRefusesTheRest() {
        assertEquals(10, Landfill.accept(0, 100, 10));
        assertEquals(4, Landfill.accept(96, 100, 10));
        assertEquals(0, Landfill.accept(100, 100, 10));
        assertEquals(0, Landfill.accept(120, 100, 10), "over-full takes nothing");
    }

    @Test
    void onlyALinedLandfillTakesTailings() {
        assertTrue(Landfill.takes(false, false));
        assertFalse(Landfill.takes(false, true));
        assertTrue(Landfill.takes(true, true));
        assertTrue(Landfill.takes(true, false));
    }
}
