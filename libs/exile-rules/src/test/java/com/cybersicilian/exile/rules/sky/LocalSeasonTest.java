package com.cybersicilian.exile.rules.sky;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
}
