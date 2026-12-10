package com.cybersicilian.exile.rules.mushroom;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.calendar.Season;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Woodland mushrooms fruit in their season after rain (#1776). */
class FlushTest {
    @Test
    void fruitsInSeasonAfterRainAndDiesBackDry() {
        Flush.State s = new Flush.State(0, false);
        Random r = new Random(7);
        for (int i = 0; i < 50; i++) s = Flush.next(s, Species.OYSTER, Season.AUTUMN, false, r.nextDouble());
        assertFalse(s.fruiting(), "no rain, no caps");
        s = Flush.next(s, Species.OYSTER, Season.AUTUMN, true, 0);
        assertEquals(Flush.SOAKED, s.wet());
        assertFalse(s.fruiting(), "not while it rains");
        s = Flush.next(s, Species.OYSTER, Season.AUTUMN, false, 0.1);
        assertTrue(s.fruiting(), "after the rain");
        for (int i = 0; i < 400; i++) s = Flush.next(s, Species.OYSTER, Season.AUTUMN, false, r.nextDouble());
        assertFalse(s.fruiting(), "dried out");
    }

    @Test
    void noCapsOutOfSeason() {
        Flush.State s = Flush.next(new Flush.State(Flush.SOAKED, true), Species.DEATH_CAP, Season.WINTER, false, 0);
        assertEquals(new Flush.State(0, false), s);
        s = Flush.next(new Flush.State(Flush.SOAKED, false), Species.DEATH_CAP, Season.WINTER, false, 0);
        assertFalse(s.fruiting());
    }

    @Test
    void everySpeciesButTheTruffleLeavesItsOwnPrint() {
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (Species s : Species.values()) if (s != Species.TRUFFLE) assertTrue(seen.add(s.printColour()) && s.print() != null, s.id());
        assertNull(Species.TRUFFLE.print());
        assertNotEquals(Species.DEATH_CAP.printColour(), Species.PUFFBALL.printColour());
    }
}
