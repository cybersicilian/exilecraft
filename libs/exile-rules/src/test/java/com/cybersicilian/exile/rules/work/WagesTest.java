package com.cybersicilian.exile.rules.work;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WagesTest {
    @Test
    void theWageIsADayOfTheTradeAtTheirLevel() {
        // a smith: one ingot a day at 30 copper, less 20 copper of ore and fuel, at level factor 1.5
        assertEquals(15.0, Wages.dayValue(1.0, 1.5, 30, 20), 1e-9);
        assertEquals(15, Wages.daily(15.0));
        assertEquals(3, Wages.daily(2.6), "rounded to the copper");
    }

    @Test
    void nobodyWorksForNothing() {
        assertEquals(Wages.MIN, Wages.daily(0));
        assertEquals(Wages.MIN, Wages.daily(Wages.dayValue(1, 1, 5, 9)), "a trade that loses money still costs a copper");
    }

    @Test
    void aDayIsPaidOnceAndStaysPaid() {
        Wages.Account a = Wages.Account.hired(10);
        Wages.Settled paid = a.settle(10, true);
        assertEquals(Wages.Outcome.PAID, paid.outcome());
        assertTrue(paid.account().paidOn(10));
        assertEquals(Wages.Outcome.PAID, paid.account().settle(10, false).outcome(), "coins gone later that day don't matter");
        assertEquals(Wages.Outcome.UNPAID, paid.account().settle(11, false).outcome(), "the next day is due again");
    }

    @Test
    void aMissIsCountedOnceADayAndTheyQuitAfterThree() {
        Wages.Account a = Wages.Account.hired(1);
        Wages.Settled s = a.settle(1, false);
        assertTrue(s.newMiss());
        assertEquals(1, s.account().unpaidStreak());
        Wages.Settled again = s.account().settle(1, false);
        assertFalse(again.newMiss());
        assertEquals(1, again.account().unpaidStreak(), "trying again the same day doesn't count twice");
        Wages.Settled two = again.account().settle(2, false);
        assertEquals(Wages.Outcome.UNPAID, two.outcome());
        Wages.Settled three = two.account().settle(3, false);
        assertEquals(Wages.Outcome.QUIT, three.outcome());
        assertEquals(Wages.QUIT_AFTER, three.account().unpaidStreak());
    }

    @Test
    void payingLateInTheDayClearsTheStreak() {
        Wages.Settled missed = Wages.Account.hired(1).settle(1, false).account().settle(2, false);
        assertEquals(2, missed.account().unpaidStreak());
        Wages.Settled paid = missed.account().settle(2, true);
        assertEquals(Wages.Outcome.PAID, paid.outcome());
        assertEquals(0, paid.account().unpaidStreak());
    }
}
