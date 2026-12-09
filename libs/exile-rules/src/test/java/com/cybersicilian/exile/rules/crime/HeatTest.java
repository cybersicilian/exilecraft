package com.cybersicilian.exile.rules.crime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class HeatTest {
    private static final UUID THIEF = UUID.randomUUID(), TOWN = UUID.randomUUID();

    private static Crime crime(CrimeKind kind, long value) {
        return Crime.of(kind, THIEF, null, value);
    }

    @Test
    void aCrimeAddsItsSeverityTimesTheCharterWeight() {
        Charter fair = Charter.of(Charter.Temper.FAIR), strict = Charter.of(Charter.Temper.STRICT);
        assertEquals(2, Heat.of(crime(CrimeKind.THEFT, 0), fair));
        assertEquals(5, Heat.of(crime(CrimeKind.MURDER, 0), fair));
        assertEquals(3, Heat.of(crime(CrimeKind.THEFT, 0), strict));
        assertTrue(Heat.of(crime(CrimeKind.MURDER, 0), strict) > Heat.of(crime(CrimeKind.MURDER, 0), fair));
    }

    @Test
    void whatWasTakenAddsAPointEveryFiveHundredCopperUpToFive() {
        Charter fair = Charter.of(Charter.Temper.FAIR);
        assertEquals(2, Heat.of(crime(CrimeKind.THEFT, 499), fair));
        assertEquals(3, Heat.of(crime(CrimeKind.THEFT, 500), fair));
        assertEquals(7, Heat.of(crime(CrimeKind.THEFT, 1_000_000), fair));
    }

    @Test
    void aKindTheCharterDoesNotCountAddsNothing() {
        assertEquals(0, Heat.of(crime(CrimeKind.TRESPASS, 0), Charter.of(Charter.Temper.LAX)));
        assertEquals(0, Heat.of(crime(CrimeKind.SMUGGLING, 900), Charter.of(Charter.Temper.FREE_PORT)));
        assertEquals(0, Heat.of(crime(CrimeKind.MURDER, 900), Charter.of(Charter.Temper.LAWLESS)));
    }

    @Test
    void bandsStartAtTheirThresholds() {
        assertEquals(Heat.Band.CLEAN, Heat.band(0));
        assertEquals(Heat.Band.SUSPECT, Heat.band(Heat.SUSPECT));
        assertEquals(Heat.Band.SUSPECT, Heat.band(Heat.WANTED - 1));
        assertEquals(Heat.Band.WANTED, Heat.band(Heat.WANTED));
        assertEquals(Heat.Band.OUTLAW, Heat.band(Heat.OUTLAW));
        // one seen theft makes a suspect; two make you wanted
        Charter fair = Charter.of(Charter.Temper.FAIR);
        int theft = Heat.of(crime(CrimeKind.THEFT, 0), fair);
        assertEquals(Heat.Band.SUSPECT, Heat.band(theft));
        assertEquals(Heat.Band.WANTED, Heat.band(2 * theft));
    }

    @Test
    void heatFadesAPointAQuietDayAndNeverBelowNothing() {
        assertEquals(5, Heat.fade(7, 2));
        assertEquals(0, Heat.fade(3, 10));
        assertEquals(7, Heat.fade(7, -4));
    }

    @Test
    void bountyFineAndSentenceFollowHeatAndCharter() {
        Charter fair = Charter.of(Charter.Temper.FAIR);
        assertEquals(4 * fair.copperPerHeat(), Heat.bounty(4, fair));
        assertEquals(Math.round(Heat.bounty(4, fair) * fair.fineShare()), Heat.fine(4, fair));
        assertEquals(4 * fair.jailSecondsPerHeat(), Heat.sentenceSeconds(4, fair));
        assertEquals(0, Heat.bounty(-3, fair));
        Standing s = Heat.standing(TOWN, THIEF, 4, fair);
        assertEquals(Heat.Band.WANTED, s.band());
        assertEquals(Heat.bounty(4, fair), s.bountyCopper());
        assertTrue(Standing.clean(TOWN, THIEF).clean());
    }
}
