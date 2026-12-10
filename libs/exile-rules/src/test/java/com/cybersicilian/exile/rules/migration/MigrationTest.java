package com.cybersicilian.exile.rules.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.calendar.Reckonings;
import com.cybersicilian.exile.rules.migration.Migration.Migrant;
import com.cybersicilian.exile.rules.sky.LocalSeason;
import org.junit.jupiter.api.Test;

class MigrationTest {
    private static final Migrant GOOSE = new Migrant(60, 25, 30);
    private static final double MIDSUMMER = 62.5, MIDWINTER = 146.5, AUTUMN = 104, SPRING = 20;

    private static double presence(double day, double latitude) {
        return GOOSE.presence(LocalSeason.at(day, latitude), latitude);
    }

    @Test
    void migrantsArriveAndLeaveWithTheSeason() {
        assertEquals(1, presence(MIDSUMMER, 60), 1e-9);
        assertEquals(0, presence(MIDWINTER, 60), 1e-9);
        assertEquals(1, presence(MIDWINTER, 25), 1e-9);
        assertEquals(0, presence(MIDSUMMER, 25), 1e-9);
    }

    @Test
    void theSouthsMigrantsKeepItsOwnYear() {
        for (double day = 0; day < Reckonings.FALL.yearDays(); day++) {
            assertEquals(presence(day, 50), presence(day + 84, -50), 1e-9);
        }
        assertEquals(1, presence(MIDWINTER, -60), 1e-9);
    }

    @Test
    void presenceNeverJumps() {
        for (double lat = -90; lat <= 90; lat += 5) {
            for (double day = 0; day < Reckonings.FALL.yearDays(); day += 0.5) {
                assertTrue(Math.abs(presence(day, lat) - presence(day + 0.5, lat)) < 0.05);
            }
        }
    }

    @Test
    void flocksFlyTowardWarmthInAutumnAndBackInSpring() {
        assertEquals(-1, Migration.heading(LocalSeason.at(AUTUMN, 50), 50));
        assertEquals(1, Migration.heading(LocalSeason.at(SPRING, 50), 50));
        // South: the same days are its spring and its autumn, and its warmth lies north.
        assertEquals(-1, Migration.heading(LocalSeason.at(AUTUMN, -50), -50));
        assertEquals(1, Migration.heading(LocalSeason.at(SPRING, -50), -50));
        assertEquals(0, Migration.heading(LocalSeason.at(MIDSUMMER, 50), 50));
        assertEquals(0, Migration.heading(LocalSeason.at(MIDWINTER, -50), -50));
        for (double day = 0; day < Reckonings.FALL.yearDays(); day++) {
            assertEquals(0, Migration.heading(LocalSeason.at(day, 0), 0));
        }
    }
}
