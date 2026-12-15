package com.cybersicilian.exile.rules.crime;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BountyRulesTest {
    @Test
    void aPosterGrowsWithEachEscapeUpToTheMost() {
        assertEquals(150, BountyRules.posted(1));
        assertEquals(150, BountyRules.posted(0), "a poster never offers less than the base");
        assertEquals(225, BountyRules.posted(2));
        assertEquals(300, BountyRules.posted(3));
        assertEquals(BountyRules.MOST_COPPER, BountyRules.posted(40));
    }

    @Test
    void aPartySharesEquallyAndTheOddCopperStays() {
        assertEquals(150, BountyRules.share(150, 1));
        assertEquals(50, BountyRules.share(150, 3));
        assertEquals(37, BountyRules.share(150, 4));
        assertEquals(150, BountyRules.share(150, 0), "nobody counted is one hunter");
    }

    @Test
    void theBonusRaisesTheShareAndThePoorTownPaysWhatItHas() {
        assertEquals(150, BountyRules.pays(150, 0, 1000));
        assertEquals(195, BountyRules.pays(150, 0.3, 1000), "+30% bounty coin at 99");
        assertEquals(300, BountyRules.pays(150, 7, 1000), "the bonus is never more than double");
        assertEquals(40, BountyRules.pays(150, 0.3, 40));
        assertEquals(0, BountyRules.pays(150, 0.3, -5));
    }

    @Test
    void theRetainerIsWeeklyForAHunterWhoClearedAPosterWhileTheRoadsAreKept() {
        assertTrue(BountyRules.retainerDue(true, 1, false, 10, 17));
        assertFalse(BountyRules.retainerDue(true, 1, false, 10, 16), "not yet a week");
        assertFalse(BountyRules.retainerDue(false, 3, false, 10, 30), "no perk");
        assertFalse(BountyRules.retainerDue(true, 0, false, 10, 30), "cleared nothing here");
        assertFalse(BountyRules.retainerDue(true, 2, true, 10, 30), "a leader is at large again");
        assertEquals(BountyRules.RETAINER_COPPER, BountyRules.retainer(5000));
        assertEquals(12, BountyRules.retainer(12));
        assertEquals(0, BountyRules.retainer(-3));
    }

    @Test
    void wantedShowsATakenPostersTargetWhenNear() {
        assertTrue(BountyRules.shown(20, true, 128));
        assertFalse(BountyRules.shown(19, true, 10));
        assertFalse(BountyRules.shown(99, false, 10), "the poster was not taken");
        assertFalse(BountyRules.shown(99, true, 128.5));
    }
}
