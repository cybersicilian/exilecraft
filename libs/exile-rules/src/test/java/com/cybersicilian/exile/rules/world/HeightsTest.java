package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.calendar.Season;
import org.junit.jupiter.api.Test;

class HeightsTest {
    @Test
    void sprintingDownScreeSlidesFasterTheSteeperItFalls() {
        assertEquals(0.3, Heights.screeBonus(true, true, false, 1), 1e-12);
        assertEquals(0.6, Heights.screeBonus(true, true, false, 2), 1e-12);
        assertEquals(0.6, Heights.screeBonus(true, true, false, 5), 1e-12);
    }

    @Test
    void noRunOffScreeWalkingSneakingOrUphill() {
        assertEquals(0, Heights.screeBonus(false, true, false, 2));
        assertEquals(0, Heights.screeBonus(true, false, false, 2));
        assertEquals(0, Heights.screeBonus(true, true, true, 2));
        assertEquals(0, Heights.screeBonus(true, true, false, 0));
        assertEquals(0, Heights.screeBonus(true, true, false, -1));
    }

    @Test
    void snowMeltsByDayUnderOpenSkyOutsideWinter() {
        for (Season s : new Season[] {Season.SPRING, Season.SUMMER, Season.AUTUMN})
            assertTrue(Heights.meltsNow(s, true, true), s.id());
        assertFalse(Heights.meltsNow(Season.WINTER, true, true));
        assertFalse(Heights.meltsNow(Season.SUMMER, false, true));
        assertFalse(Heights.meltsNow(Season.SUMMER, true, false));
    }
}
