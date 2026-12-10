package com.cybersicilian.exile.rules.sky;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.calendar.Reckonings;
import com.cybersicilian.exile.rules.calendar.Season;
import org.junit.jupiter.api.Test;

class LocalSeasonTest {
    private static final double YEAR = Reckonings.FALL.yearDays();
    private static final double TROPIC = SkyCalibration.FALL.axialTilt();

    @Test
    void theNorthKeepsTheCalendar() {
        for (double day = 0; day < YEAR; day += 0.5) {
            LocalSeason s = LocalSeason.at(day, 45);
            assertEquals(day, s.dayOfYear(), 1e-9);
            assertEquals(Reckonings.FALL.season((long) day), s.season());
            assertEquals(s, LocalSeason.at(day, 90));
            assertEquals(s, LocalSeason.at(day, TROPIC));
        }
    }

    @Test
    void theSouthIsHalfAYearOn() {
        for (double day = 0; day < YEAR; day += 0.5) {
            LocalSeason north = LocalSeason.at(day, 45), south = LocalSeason.at(day, -45);
            assertEquals((north.month() + 6) % 12, south.month());
            assertEquals((day + YEAR / 2) % YEAR, south.dayOfYear(), 1e-9);
            assertEquals(Season.values()[(north.season().ordinal() + 2) % 4], south.season());
        }
        int longnight = Reckonings.FALL.monthIndex("longnight");
        assertEquals(Season.SUMMER, LocalSeason.at(longnight * 14 + 6.5, -60).season());
    }

    @Test
    void theEquatorIsMidsummerAllYearAndHasNoSeam() {
        int highsun = Reckonings.FALL.monthIndex("highsun");
        for (double day = 0; day < YEAR; day += 0.5) {
            assertEquals(highsun, LocalSeason.at(day, 0).month());
            assertEquals(LocalSeason.at(day, 0.5).month(), LocalSeason.at(day, -0.5).month());
            // A step of latitude never jumps more than one month, pole to pole.
            int last = LocalSeason.at(day, -90).month();
            for (double lat = -90; lat <= 90; lat += 0.25) {
                int month = LocalSeason.at(day, lat).month();
                int step = Math.floorMod(month - last, 12);
                assertTrue(step <= 1 || step == 11, "day " + day + " at " + lat + ": " + last + " to " + month);
                last = month;
            }
        }
    }

    @Test
    void theSeasonTurnsOnlyWithTheMonth() {
        for (double lat = -90; lat <= 90; lat += 1.5) {
            for (int month = 0; month < 12; month++) {
                int here = LocalSeason.at(month * 14, lat).month();
                assertEquals(here, LocalSeason.at(month * 14 + 13.99, lat).month());
            }
        }
    }

    @Test
    void theYearWraps() {
        assertEquals(LocalSeason.at(3, -50), LocalSeason.at(3 + YEAR, -50));
        assertEquals(LocalSeason.at(YEAR - 3, 10), LocalSeason.at(-3, 10));
    }

    @Test
    void theNextTurnCountsDownToItsMonth() {
        int frost = Reckonings.FALL.monthIndex("frost"), thaw = Reckonings.FALL.monthIndex("thaw");
        // Five days into Salting in the north: Frost (winter) in 9 days.
        LocalSeason.Turn north = LocalSeason.nextTurn((frost - 1) * 14 + 5, 45).orElseThrow();
        assertEquals(Season.WINTER, north.season());
        assertEquals(frost, north.month());
        assertEquals(9, north.days(), 1e-9);
        // The same day in the south is Blossom's: summer comes at Haying, in 9 days.
        LocalSeason.Turn south = LocalSeason.nextTurn((frost - 1) * 14 + 5, -45).orElseThrow();
        assertEquals(Season.SUMMER, south.season());
        assertEquals(9, south.days(), 1e-9);
        // On a month's first day the turn a whole season off is three months away.
        LocalSeason.Turn far = LocalSeason.nextTurn(frost * 14, 60).orElseThrow();
        assertEquals(Season.SPRING, far.season());
        assertEquals(thaw, far.month());
        assertEquals(42, far.days(), 1e-9);
    }

    @Test
    void theNextTurnMatchesTheSeasonAtItsDay() {
        for (double lat = -90; lat <= 90; lat += 7.5) {
            for (double day = 0; day < YEAR; day += 3.5) {
                LocalSeason now = LocalSeason.at(day, lat);
                double here = lat;
                double from = day;
                LocalSeason.nextTurn(day, lat).ifPresent(turn -> {
                    assertTrue(turn.days() > 0 && turn.days() <= YEAR, "from " + from + " at " + here);
                    assertEquals(turn.season(), LocalSeason.at(from + turn.days(), here).season());
                    assertEquals(now.season(), LocalSeason.at(from + turn.days() - 0.01, here).season());
                });
            }
        }
    }

    @Test
    void theDeepTropicsNeverTurn() {
        for (double day = 0; day < YEAR; day += 1) {
            assertFalse(LocalSeason.nextTurn(day, 0).isPresent());
            assertFalse(LocalSeason.nextTurn(day, -1).isPresent());
        }
    }
}
