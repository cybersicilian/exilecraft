package com.cybersicilian.exile.rules.work;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class DayHireTest {
    static final UUID ME = UUID.randomUUID(), YOU = UUID.randomUUID();

    @Test
    void aHireLastsOneDayAndExtendsByADay() {
        DayHire.Contract c = DayHire.hire(ME, 1000);
        assertEquals(1000 + DayHire.DAY, c.until());
        assertFalse(c.aggressive(), "passive until told otherwise");
        assertFalse(c.over(1000 + DayHire.DAY));
        assertTrue(c.over(1001 + DayHire.DAY));
        assertEquals(24, c.hoursLeft(1000));
        assertEquals(1000 + 2 * DayHire.DAY, c.extended().until());
        assertEquals(0, c.hoursLeft(1_000_000));
    }

    @Test
    void theWageHasAFloorAndGuardsCostMore() {
        assertEquals(20, DayHire.wage(1, 1.0, false), "a station wage of one still hires at the floor");
        assertEquals(40, DayHire.wage(40, 1.0, false), "a skilled trade is paid its day");
        assertEquals(30, DayHire.wage(1, 1.0, true));
        assertEquals(40, DayHire.wage(1, 2.0, false), "the floor follows the price level");
    }

    @Test
    void membersOfTheTownPayHalf() {
        assertEquals(15, DayHire.playerShare(30, true));
        assertEquals(30, DayHire.playerShare(30, false));
        assertEquals(Wages.MIN, DayHire.playerShare(1, true));
    }

    @Test
    void someoneElsesHandIsNotFreeUntilTheirDayIsOver() {
        DayHire.Contract c = DayHire.hire(YOU, 0);
        assertFalse(DayHire.free(c, ME, 10));
        assertTrue(DayHire.free(c, YOU, 10));
        assertTrue(DayHire.free(c, ME, DayHire.DAY + 1));
        assertTrue(DayHire.free(null, ME, 0));
        assertTrue(c.stance(true).aggressive());
    }
}
