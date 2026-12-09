package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The town clock's arithmetic (#2758): a time of day back to day ticks, night, and the lamplighter's duty. */
class TownClockTest {
    /** Vanilla's {@code DimensionType.timeOfDay}: the celestial angle a day time shows. */
    private static double vanilla(long dayTime) {
        double d = dayTime / 24000.0 - 0.25;
        d -= Math.floor(d);
        double e = 0.5 - Math.cos(d * Math.PI) / 2.0;
        return (d * 2.0 + e) / 3.0;
    }

    @Test
    void aTimeOfDayGoesBackToTheDayTimeThatShowsIt() {
        for (long t = 0; t < 24000; t += 250) {
            long back = DayPlan.dayTicks(vanilla(t));
            long off = Math.min(Math.floorMod(back - t, 24000L), Math.floorMod(t - back, 24000L));
            assertTrue(off <= 1, "day time " + t + " came back as " + back);
        }
    }

    @Test
    void theTownsPhasesFollowItsOwnTimeOfDay() {
        assertEquals(DayPlan.Phase.WORK, DayPlan.at(DayPlan.dayTicks(0.0), 0), "noon is work time");
        assertEquals(DayPlan.Phase.SLEEP, DayPlan.at(DayPlan.dayTicks(0.5), 0), "midnight is bed time");
    }

    @Test
    void nightIsVanillasDark() {
        assertTrue(DayPlan.dark(0.5), "midnight is night");
        assertFalse(DayPlan.dark(0.0), "noon is day");
        assertFalse(DayPlan.dark(vanilla(12000)), "vanilla's 12000 is still day");
        assertTrue(DayPlan.dark(vanilla(14000)), "vanilla's 14000 is night");
    }

    @Test
    void aTownKeepsLamplightersForItsLamps() {
        assertEquals(0, Duties.lamplightersWanted(0, 20), "no lamps, no lamplighter");
        assertEquals(0, Duties.lamplightersWanted(10, Duties.WATCH_FROM - 1), "a steading's lamps turn on their own");
        assertEquals(1, Duties.lamplightersWanted(10, 8));
        assertEquals(2, Duties.lamplightersWanted(Duties.LAMPS_PER_LIGHTER + 1, 9));
        assertEquals(1, Duties.lamplightersWanted(100, 4), "never more than one in three of the people");
        assertFalse(Duties.watches(Duties.LAMPLIGHTER), "a lamplighter does not stand the watch");
        assertTrue(Duties.watches(Duties.GUARD));
    }

    @Test
    void theBooksDraftALamplighterAndNoGuardIsTakenForIt() {
        Settlement s = new Settlement(UUID.randomUUID(), "Lampwick", 0);
        for (int i = 0; i < 8; i++) s.people.add(new Townsperson(UUID.randomUUID(), null));
        s.lamps = 12;
        s.keepWatch();
        s.keepLamps();
        long guards = s.people.stream().filter(p -> Duties.GUARD.equals(p.profession)).count();
        long lighters = s.people.stream().filter(p -> Duties.LAMPLIGHTER.equals(p.profession)).count();
        assertEquals(1, lighters, "one lamplighter for twelve lamps");
        assertEquals(Duties.guardsWanted(8, 0), guards, "the watch is kept as before");
        s.lamps = 0;
        s.keepLamps();
        assertEquals(0, s.people.stream().filter(p -> Duties.LAMPLIGHTER.equals(p.profession)).count(), "no lamps: stood down");
    }
}
