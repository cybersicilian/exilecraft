package com.cybersicilian.exile_wilderness.world.sea;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The Boundary Seas round the south pole of a sphere of radius 3,189 (Ian, 2026-12-01). */
class BoundarySeaTest {
    private static final BoundarySea SEA = BoundarySea.parse(JsonParser.parseString(
            "{\"sphere_radius\": 3189, \"width\": 256, \"continents\": [\"tectonic:noise/raw_continents\"]}")
            .getAsJsonObject(), 10000);

    @Test
    void theSphereSetsThePoleAndTheLand() {
        assertEquals(10019, SEA.pole(), 1e-9, "pi x 3,189, rounded: the south pole");
        assertEquals(9763, SEA.radius(), "16 chunks of sea round the pole");
        assertEquals(3189, SEA.sphere(), 0.5);
        assertEquals(10019, SEA.half());
    }

    @Test
    void theSeaStartsAtTheLandsCircle() {
        assertFalse(SEA.sea(9762, 0));
        assertTrue(SEA.sea(9764, 0));
        assertFalse(SEA.sea(6900, 6900), "9,758 out: land");
        assertTrue(SEA.sea(6910, 6910), "9,772 out: sea, the same on every bearing");
    }

    @Test
    void theLandFallsToTheSeaOverTheShore() {
        assertEquals(0, SEA.toward(9000, 0), "inland of the shore band");
        assertEquals(0.5, SEA.toward(9507, 0), 1e-9, "the band's middle");
        assertEquals(1, SEA.toward(9763, 0), 1e-9);
        assertEquals(0.8, SEA.continents(0.8, 100, 100), 1e-9, "inland the terrain keeps its own");
        assertEquals(-0.47, SEA.continents(0.8, 0, 9900), 1e-9, "past the circle, deep ocean");
        assertEquals(-0.47, SEA.continents(-0.9, -9900, 0), 1e-9, "and no island band");
    }

    @Test
    void theFoundryStandsOnLand() {
        BoundarySea s = BoundarySea.parse(JsonParser.parseString("{\"sphere_radius\": 3189, \"width\": 256, "
                + "\"home\": {\"radius\": 384, \"shore\": 640, \"continentalness\": 0.2}}").getAsJsonObject(), 10000);
        assertEquals(0.2, s.continents(-0.6, 0, 0), 1e-9, "deep sea at the Foundry is lifted to inland");
        assertEquals(0.2, s.continents(-0.6, 300, 200), 1e-9, "all the way to the home land's radius");
        assertEquals(0.7, s.continents(0.7, 100, 0), 1e-9, "higher ground keeps its own");
        assertEquals(-0.2, s.continents(-0.6, 704, 0), 1e-9, "halfway through its shore, halfway up");
        assertEquals(-0.6, s.continents(-0.6, 0, 1024), 1e-9, "past its shore, the terrain's own");
        assertEquals(-0.47, s.continents(0.8, 0, 9900), 1e-9, "the Boundary Seas are untouched");
        assertEquals(-0.6, SEA.continents(-0.6, 0, 0), 1e-9, "no home land without one in the data");
    }

    @Test
    void theWakeIsMostlyLand() {
        BoundarySea s = BoundarySea.parse(JsonParser.parseString("{\"sphere_radius\": 3189, \"width\": 256, "
                + "\"home\": {\"radius\": 300, \"shore\": 1500}, \"sea_share\": 0.35}").getAsJsonObject(), 10000);
        assertEquals(0.1, s.continents(-0.6, 200, 200), 1e-9, "the Foundry's ground is inland, by default 0.1");
        assertTrue(s.continents(-0.6, 600, 0) > -0.15, "even deep sea is land 600 out");
        assertTrue(s.continents(-0.35, 900, 0) > -0.15, "a middling sea is land 900 out");
        assertTrue(s.continents(-0.6, 1200, 0) < -0.15, "deep sea at the Wake's edge stays sea (Ian: it can have ocean)");
        assertEquals(-0.6, s.continents(-0.6, 1800, 0), 1e-9, "the Settling's own sea past the home land");
        assertEquals(0.35, s.seaShare(), 1e-9, "the sea share every seed is held to");
        assertEquals(0, SEA.seaShare(), 1e-9, "none set: the flat map's share is kept");
    }

    @Test
    void sailingOverThePoleComesBackOnTheOppositeBearing() {
        assertArrayEquals(new double[] {0, 0}, SEA.wrap(10019, 0), 1e-9, "on the pole, not yet over");
        assertArrayEquals(new double[] {0, 0}, SEA.wrap(7000, 7000), 1e-9, "9,899 out: short of the pole");
        double[] east = SEA.wrap(10023, 5);
        double[] to = {10023 + east[0], 5 + east[1]};
        assertEquals(10015, Math.hypot(to[0], to[1]), 0.01, "4 past the pole is 4 short of it");
        assertTrue(to[0] < 0 && to[1] < 0, "due east (a little south) comes in due west (a little north)");
        double r = Math.hypot(7100, 7100); // 10,041 out, south-east: every bearing crosses at the same distance
        double[] corner = SEA.wrap(7100, 7100);
        assertEquals(-7100 - 7100 * (2 * 10019 - r) / r, corner[0], 1e-9);
        assertEquals(corner[0], corner[1], 1e-9);
    }

    @Test
    void theFarSideIsLoadedAhead() {
        assertArrayEquals(new double[] {-9990, 0}, SEA.across(9990, 0, 96), 1e-9);
        assertArrayEquals(new double[] {0, 9950}, SEA.across(0, -9950, 96), 1e-9);
        assertNull(SEA.across(5000, 0, 96), "not near the pole");
    }

    @Test
    void vanillaBorderStandsPastThePole() {
        assertEquals(2 * (10019 + 1024), SEA.borderSize(), 1e-9);
    }

    @Test
    void readsTheRingData() {
        BoundarySea s = BoundarySea.parse(JsonParser.parseString(
                "{\"width\": 256, \"continents\": [\"a:b\", \"c:d\"]}").getAsJsonObject(), 10000);
        assertEquals(10000, s.radius(), "without a sphere the land is world_border");
        assertEquals(10256, s.pole(), 1e-9);
        assertEquals(512, s.shore());
        assertEquals(List.of("a:b", "c:d"), s.continents());
        assertFalse(BoundarySea.NONE.on());
        assertArrayEquals(new double[] {0, 0}, BoundarySea.NONE.wrap(1e9, 0), 1e-9);
        assertNull(BoundarySea.NONE.across(1e9, 0, 96));
        assertFalse(BoundarySea.NONE.sea(1e6, 1e6));
    }
}
