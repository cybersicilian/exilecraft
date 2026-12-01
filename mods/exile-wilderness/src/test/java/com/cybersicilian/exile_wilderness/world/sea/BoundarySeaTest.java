package com.cybersicilian.exile_wilderness.world.sea;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.util.List;
import org.junit.jupiter.api.Test;

class BoundarySeaTest {
    private static final BoundarySea SEA = new BoundarySea(10000, 256, 512, -0.47, 1024,
            List.of("tectonic:noise/raw_continents"));

    @Test
    void theSeaStartsAtTheCircle() {
        assertFalse(SEA.sea(9999, 0));
        assertTrue(SEA.sea(10001, 0));
        assertFalse(SEA.sea(7000, 7000), "9,899 out: land");
        assertTrue(SEA.sea(7100, 7100), "10,041 out: sea, in a corner of the square");
        assertTrue(SEA.sea(10200, -10200), "the square's corner is sea");
    }

    @Test
    void theLandFallsToTheSeaOverTheShore() {
        assertEquals(0, SEA.toward(9000, 0), "inland of the shore band");
        assertEquals(0.5, SEA.toward(9744, 0), 1e-9, "the band's middle");
        assertEquals(1, SEA.toward(10000, 0), 1e-9);
        assertEquals(1, SEA.toward(10200, 10200), 1e-9);
        assertEquals(0.8, SEA.continents(0.8, 100, 100), 1e-9, "inland the terrain keeps its own");
        assertEquals(-0.47, SEA.continents(0.8, 0, 10100), 1e-9, "past the circle, deep ocean");
        assertEquals(-0.47, SEA.continents(-0.9, -10100, 0), 1e-9, "and no island band");
        double mid = SEA.continents(0.5, 9744, 0);
        assertTrue(mid < 0.5 && mid > -0.47, "between, part way");
    }

    @Test
    void crossingTheSquareComesInFromTheOppositeEdge() {
        assertEquals(10256, SEA.half(), "16 chunks of sea past the land at its narrowest");
        assertEquals(0, SEA.wrap(10256));
        assertEquals(-20512, SEA.wrap(10256.5));
        assertEquals(20512, SEA.wrap(-10257));
        assertEquals(0, SEA.wrap(0));
        double x = 10260;
        assertEquals(-10252, x + SEA.wrap(x), "4 past the east edge is 4 in from the west");
    }

    @Test
    void theFarSideIsLoadedAhead() {
        assertEquals(-10312, SEA.across(10200, 96), 1e-9);
        assertEquals(10312, SEA.across(-10200, 96), 1e-9);
        assertEquals(5000, SEA.across(5000, 96), 1e-9, "not near an edge");
    }

    @Test
    void vanillaBorderStandsPastTheWrap() {
        assertEquals(2 * (10256 + 1024), SEA.borderSize(), 1e-9);
    }

    @Test
    void readsTheRingData() {
        BoundarySea s = BoundarySea.parse(JsonParser.parseString(
                "{\"width\": 256, \"continents\": [\"a:b\", \"c:d\"]}").getAsJsonObject(), 10000);
        assertEquals(10256, s.half());
        assertEquals(512, s.shore());
        assertEquals(List.of("a:b", "c:d"), s.continents());
        assertFalse(BoundarySea.NONE.on());
        assertEquals(0, BoundarySea.NONE.wrap(1e9));
        assertFalse(BoundarySea.NONE.sea(1e6, 1e6));
    }
}
