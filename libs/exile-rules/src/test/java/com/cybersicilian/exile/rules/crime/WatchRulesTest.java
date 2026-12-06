package com.cybersicilian.exile.rules.crime;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.crime.WatchRules.Response;
import org.junit.jupiter.api.Test;

class WatchRulesTest {
    @Test
    void eachBandHasItsResponse() {
        assertEquals(Response.NONE, WatchRules.response(Heat.Band.CLEAN, false, false));
        assertEquals(Response.SHADOW, WatchRules.response(Heat.Band.SUSPECT, false, false));
        assertEquals(Response.CHALLENGE, WatchRules.response(Heat.Band.WANTED, false, false));
        assertEquals(Response.ATTACK, WatchRules.response(Heat.Band.OUTLAW, false, false));
    }

    @Test
    void resistingTurnsTheWatchAndLookingAwayBeatsEverything() {
        assertEquals(Response.ATTACK, WatchRules.response(Heat.Band.WANTED, true, false));
        assertEquals(Response.ATTACK, WatchRules.response(Heat.Band.CLEAN, true, false), "a hunt outlasts a paid fine only until cleared");
        assertEquals(Response.NONE, WatchRules.response(Heat.Band.OUTLAW, true, true));
        assertEquals(Response.NONE, WatchRules.response(Heat.Band.WANTED, false, true));
    }

    @Test
    void sentencesShrinkWithDoingTimeButNeverBelowTheFloor() {
        assertEquals(60, WatchRules.sentenceSeconds(60, 0, false));
        assertEquals(42, WatchRules.sentenceSeconds(60, 0.3, false));
        assertEquals(40, WatchRules.sentenceSeconds(60, 0, true), "a model prisoner serves two thirds");
        assertEquals(28, WatchRules.sentenceSeconds(60, 0.3, true));
        assertEquals(WatchRules.MIN_SENTENCE_SECONDS, WatchRules.sentenceSeconds(5, 0, false));
        assertEquals(WatchRules.MIN_SENTENCE_SECONDS, WatchRules.sentenceSeconds(-10, 2, true));
        assertEquals(60, WatchRules.sentenceSeconds(60, Double.NaN, false));
    }

    @Test
    void breakingOutCostsHalfTheHeatAtLeastTheFloor() {
        assertEquals(WatchRules.ESCAPE_MIN_HEAT, WatchRules.escapeHeat(4));
        assertEquals(5, WatchRules.escapeHeat(10));
        assertEquals(10, WatchRules.escapeHeat(19));
        assertEquals(WatchRules.ESCAPE_MIN_HEAT, WatchRules.escapeHeat(-3));
    }

    @Test
    void waysOutAreCheaperThanTheFine() {
        long fine = 200;
        assertEquals(100, WatchRules.goodsFine(fine));
        assertEquals(100, WatchRules.greaseFine(fine));
        assertEquals(120, WatchRules.bribeBase(fine));
        assertEquals(1, WatchRules.bribeBase(0), "a bribe is never free");
        assertEquals(0, WatchRules.goodsFine(-5));
        assertTrue(Persuasion.bribeCost(WatchRules.bribeBase(fine), 99, 0.3) < WatchRules.bribeBase(fine));
    }

    @Test
    void severityFollowsHeat() {
        assertEquals(1, WatchRules.severity(0));
        assertEquals(1, WatchRules.severity(Heat.WANTED));
        assertEquals(3, WatchRules.severity(10));
        assertEquals(4, WatchRules.severity(Heat.OUTLAW - 1));
        assertEquals(5, WatchRules.severity(100));
    }

    @Test
    void thePayrollNeedsThreeBribesAndLastsAWeek() {
        assertFalse(WatchRules.onPayroll(2, 10, 10));
        assertTrue(WatchRules.onPayroll(3, 10, 10));
        assertTrue(WatchRules.onPayroll(3, 10, 16));
        assertFalse(WatchRules.onPayroll(3, 10, 17));
        assertFalse(WatchRules.onPayroll(5, 10, 9), "a day before the bribe is no week of it");
    }

    @Test
    void theSentenceCountsDownInRealSeconds() {
        assertEquals(40, WatchRules.secondsLeft(40, 0));
        assertEquals(30, WatchRules.secondsLeft(40, 200));
        assertEquals(0, WatchRules.secondsLeft(40, 900));
        assertFalse(WatchRules.served(40, 780));
        assertTrue(WatchRules.served(40, 800));
        assertEquals(0.5, WatchRules.servedShare(40, 400), 1e-9);
        assertEquals(1, WatchRules.servedShare(0, 0), 1e-9);
        assertEquals(2, WatchRules.hoursServed(100));
        assertEquals(0, WatchRules.hoursServed(49));
    }
}
