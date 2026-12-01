package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.FactionStanding.Change;
import com.cybersicilian.exile.rules.FactionStanding.Event;
import com.cybersicilian.exile.rules.FactionStanding.Tier;
import org.junit.jupiter.api.Test;

class FactionStandingTest {
    private static final FactionStanding.Tuning T = FactionStanding.Tuning.DEFAULTS;

    @Test
    void thresholdsMatchIansCall() {
        assertEquals(Tier.HOSTILE, FactionStanding.tier(-26, false, T));
        assertEquals(Tier.WARY, FactionStanding.tier(-25, false, T));
        assertEquals(Tier.WARY, FactionStanding.tier(24, false, T));
        assertEquals(Tier.FRIENDLY, FactionStanding.tier(25, false, T));
        assertEquals(Tier.FRIENDLY, FactionStanding.tier(59, false, T));
        assertEquals(Tier.ALLIED, FactionStanding.tier(60, false, T));
    }

    @Test
    void giftsRaiseStandingPastFriendlyThenAllied() {
        int s = FactionStanding.start(0, false);
        int day = 0, given = 0;
        while (FactionStanding.tier(s, false, T) != Tier.FRIENDLY) {
            Change c = FactionStanding.apply(s, Event.GIFT, given++, false, T);
            s = c.after();
            if (given == T.giftsPerDay()) { day++; given = 0; }
        }
        assertEquals(25, s);
        assertEquals(1, day, "five gifts at three a day: friendly on the second day");
        while (FactionStanding.tier(s, false, T) != Tier.ALLIED) {
            s = FactionStanding.apply(s, Event.GIFT, 0, false, T).after();
        }
        assertEquals(60, s);
        assertTrue(Tier.ALLIED.spares() && Tier.FRIENDLY.spares());
        assertFalse(Tier.WARY.spares() || Tier.HOSTILE.spares());
    }

    @Test
    void giftsPastTheDaysAllowanceCountForNothing() {
        assertEquals(5, FactionStanding.apply(0, Event.GIFT, 2, false, T).after());
        Change fourth = FactionStanding.apply(0, Event.GIFT, 3, false, T);
        assertEquals(0, fourth.after());
        assertFalse(fourth.moved());
    }

    @Test
    void tradeRaisesALittle() {
        assertEquals(2, FactionStanding.apply(0, Event.TRADE, 0, false, T).after());
    }

    @Test
    void aKillDropsItBackAndAResidentsMore() {
        Change member = FactionStanding.apply(30, Event.MEMBER_KILLED, 0, false, T);
        assertEquals(20, member.after());
        assertTrue(member.crossed());
        assertEquals(Tier.FRIENDLY, member.from());
        assertEquals(Tier.WARY, member.to());
        assertEquals(30, FactionStanding.apply(60, Event.RESIDENT_KILLED, 0, false, T).after());
        assertEquals(-30, FactionStanding.apply(0, Event.RECRUIT_KILLED, 0, false, T).after());
        assertEquals(Tier.HOSTILE, FactionStanding.tier(-30, false, T));
    }

    @Test
    void standingIsClampedToItsRange() {
        assertEquals(FactionStanding.MAX, FactionStanding.apply(99, Event.GIFT, 0, false, T).after());
        assertEquals(FactionStanding.MIN, FactionStanding.apply(-95, Event.RESIDENT_KILLED, 0, false, T).after());
        assertEquals(FactionStanding.MAX, FactionStanding.start(500, false));
    }

    @Test
    void aLockedFactionStaysHostile() {
        assertEquals(FactionStanding.MIN, FactionStanding.start(50, true));
        Change gift = FactionStanding.apply(FactionStanding.MIN, Event.GIFT, 0, true, T);
        assertFalse(gift.moved());
        assertEquals(Tier.HOSTILE, gift.to());
        assertEquals(Tier.HOSTILE, FactionStanding.tier(100, true, T));
        assertFalse(FactionStanding.lift(-100, 0, true, T).moved());
    }

    @Test
    void aFallLiftsToWaryButNeverLowers() {
        Change lifted = FactionStanding.lift(-50, 0, false, T);
        assertEquals(0, lifted.after());
        assertEquals(Tier.WARY, lifted.to());
        assertTrue(lifted.crossed());
        assertEquals(40, FactionStanding.lift(40, 0, false, T).after());
    }
}
