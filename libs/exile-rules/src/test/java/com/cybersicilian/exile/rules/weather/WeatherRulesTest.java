package com.cybersicilian.exile.rules.weather;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.weather.Forecast.Bearing;
import com.cybersicilian.exile.rules.weather.Forecast.Warning;
import com.cybersicilian.exile.rules.weather.Storm.Kind;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.Test;

class WeatherRulesTest {
    private static Storm storm(long id, Kind kind, int f, double x, double z, double vx, double vz) {
        return new Storm(id, kind, f, x, z, 50, vx, vz, true, 1);
    }

    @Test
    void aStormHeadingStraightAtYouArrivesWhenItsEdgeDoes() {
        // 550 blocks west, radius 50, moving east at 0.5 b/t: the edge has 500 blocks to go.
        assertEquals(1000, Forecast.arrival(storm(1, Kind.THUNDER, -1, -550, 0, 0.5, 0), 0, 0));
    }

    @Test
    void theOutlookReadsTheStormsOverheadAndOnTheirWay() {
        Storm thunder = storm(1, Kind.THUNDER, -1, -550, 0, 0.5, 0), rain = storm(2, Kind.RAIN, -1, 0, 0, 0.5, 0);
        assertEquals(Forecast.Outlook.SETTLED, Forecast.outlook(List.of(), 0, 0));
        assertEquals(new Forecast.Outlook(false, false, Forecast.Change.STORM, 1000), Forecast.outlook(List.of(thunder), 0, 0));
        // Overhead at its centre, radius 50 at 0.5 b/t: gone in 100 ticks, before the thunder comes.
        Forecast.Outlook now = Forecast.outlook(List.of(thunder, rain), 0, 0);
        assertEquals(new Forecast.Outlook(true, false, Forecast.Change.CLEARING, 100), now);
        assertTrue(now.rainingIn(99));
        assertFalse(now.rainingIn(100));
        // Rain that stands still lasts until the thunderstorm arrives.
        assertEquals(new Forecast.Outlook(true, false, Forecast.Change.STORM, 1000),
                Forecast.outlook(List.of(thunder, storm(3, Kind.RAIN, -1, 0, 0, 0, 0)), 0, 0));
    }

    @Test
    void aStormMovingAwayOrStillNeverArrives() {
        assertEquals(-1, Forecast.arrival(storm(1, Kind.THUNDER, -1, -550, 0, -0.5, 0), 0, 0));
        assertEquals(-1, Forecast.arrival(storm(1, Kind.THUNDER, -1, -550, 0, 0, 0), 0, 0));
        // Passing 200 blocks north of you misses.
        assertEquals(-1, Forecast.arrival(storm(1, Kind.THUNDER, -1, -550, -200, 0.5, 0), 0, 0));
    }

    @Test
    void theWorstStormComingIsTheOneYouHearAbout() {
        Storm rain = storm(1, Kind.RAIN, -1, -100, 0, 0.5, 0);
        Storm hail = storm(2, Kind.HAIL, -1, 0, 300, 0, -0.5);
        Storm tornado = storm(3, Kind.TORNADO, 2, 0, -2000, 0, 0.5);
        Optional<Warning> w = Forecast.next(List.of(rain, hail, tornado), 0, 0, Forecast.DAY);
        assertTrue(w.isPresent());
        assertEquals(3, w.get().storm().id());
        assertEquals(Bearing.NORTH, w.get().from());
        assertEquals(Forecast.When.BEFORE_LONG, w.get().when());
    }

    @Test
    void rainAndStormsAlreadyOverheadAreNoNews() {
        Storm overhead = storm(1, Kind.THUNDER, -1, 10, 10, 0.5, 0);
        Storm rain = storm(2, Kind.RAIN, -1, -500, 0, 0.5, 0);
        assertTrue(Forecast.next(List.of(overhead, rain), 0, 0, Forecast.DAY).isEmpty());
    }

    @Test
    void bearingsFollowMinecraftsCompass() {
        assertEquals(Bearing.EAST, Forecast.bearing(0, 0, 100, 0));
        assertEquals(Bearing.SOUTH, Forecast.bearing(0, 0, 0, 100));
        assertEquals(Bearing.NORTHWEST, Forecast.bearing(0, 0, -100, -100));
    }

    @Test
    void tornadoesGrowWithDistanceFromTheFoundry() {
        assertEquals(0, TornadoCaps.cap(TornadoCaps.DEFAULT, 500, 500));
        assertEquals(1, TornadoCaps.cap(TornadoCaps.DEFAULT, 2000, 0));
        assertEquals(3, TornadoCaps.cap(TornadoCaps.DEFAULT, 0, -7000));
        assertEquals(5, TornadoCaps.cap(TornadoCaps.DEFAULT, 9000, 0));
        assertEquals(5, TornadoCaps.cap(TornadoCaps.DEFAULT, 20000, 0));
        assertEquals(5, TornadoCaps.cap(List.of(), 0, 0));
    }

    @Test
    void landDriesFasterInSummerAndOnlyWhereItCanBurn() {
        Wildfire.Config c = Wildfire.Config.DEFAULT;
        long twoDays = 2 * Forecast.DAY;
        assertFalse(Wildfire.tinder(c, twoDays, 0.8, 0.4, Wildfire.Season.SPRING));
        assertTrue(Wildfire.tinder(c, twoDays, 0.8, 0.4, Wildfire.Season.SUMMER));
        assertFalse(Wildfire.tinder(c, 10 * Forecast.DAY, 0.95, 0.9, Wildfire.Season.SUMMER), "jungle");
        assertFalse(Wildfire.tinder(c, 10 * Forecast.DAY, 0.0, 0.5, Wildfire.Season.SUMMER), "snowy");
        assertFalse(Wildfire.tinder(c, 4 * Forecast.DAY, 0.8, 0.4, Wildfire.Season.WINTER));
    }

    @Test
    void aWindDrivenFireRunsDownwind() {
        Random rng = new Random(7);
        int ahead = 0, behind = 0;
        for (int i = 0; i < 50; i++) {
            for (int[] s : Wildfire.sparks(Wildfire.Config.DEFAULT, 1, 0, rng)) {
                if (s[0] > 0) ahead++;
                if (s[0] < 0) behind++;
            }
        }
        assertTrue(ahead > 200, "most sparks land downwind: " + ahead);
        assertEquals(0, behind);
        assertEquals(3, Wildfire.drift(0, 2), 1e-9);
        assertEquals(1, Wildfire.drift(0, 0), 1e-9);
    }

    @Test
    void floodsRiseWithDownpourAndDrainAfterTheStorm() {
        Flood.Config c = Flood.Config.DEFAULT;
        double soak = Flood.soak(c, 0, 2_399, true);
        assertEquals(0, Flood.rise(c, soak));
        soak = Flood.soak(c, soak, 1, true);
        assertEquals(1, Flood.rise(c, soak));
        assertEquals(2, Flood.rise(c, Flood.soak(c, soak, 100_000, true)), "capped");
        assertEquals(soak - 25, Flood.soak(c, soak, 100, false), 1e-9);
        assertEquals(0, Flood.soak(c, 10, 1_000, false), 1e-9);
        assertFalse(Flood.recedes(c, 5_000, 3_000));
        assertTrue(Flood.recedes(c, 6_000, 3_000));
    }

    @Test
    void heavyRainSoaksButDryStormsDont() {
        assertTrue(storm(1, Kind.THUNDER, -1, 0, 0, 0, 0).soaking());
        assertFalse(storm(1, Kind.RAIN, -1, 0, 0, 0, 0).soaking());
        assertFalse(new Storm(1, Kind.HAIL, -1, 0, 0, 50, 0, 0, false, 1).soaking());
        assertFalse(storm(1, Kind.SANDSTORM, -1, 0, 0, 0, 0).soaking());
    }

    @Test
    void whiteoutsHurtOnlyUnderTheOpenSky() {
        Exposure.Config c = Exposure.Config.DEFAULT;
        assertEquals(Exposure.Hazard.CHILL, Exposure.hazard(c, Kind.SNOWSTORM, 0.5, true));
        assertEquals(Exposure.Hazard.SCOUR, Exposure.hazard(c, Kind.SANDSTORM, 0.5, true));
        assertEquals(Exposure.Hazard.NONE, Exposure.hazard(c, Kind.SNOWSTORM, 0.5, false));
        assertEquals(Exposure.Hazard.NONE, Exposure.hazard(c, Kind.SNOWSTORM, 0.1, true));
        assertEquals(Exposure.Hazard.NONE, Exposure.hazard(c, Kind.THUNDER, 1, true));
    }

    @Test
    void onlyAFullBlizzardFreezesYouAndWarmthKeepsItOff() {
        Exposure.Config c = Exposure.Config.DEFAULT;
        assertEquals(Exposure.FULLY_FROZEN, Exposure.frostCap(c, 1.0, false));
        assertEquals(88, Exposure.frostCap(c, 0.5, false));
        assertEquals(0, Exposure.frostCap(c, 1.0, true));
        assertEquals(0, Exposure.frostCap(c, 0.2, false));
    }
}
