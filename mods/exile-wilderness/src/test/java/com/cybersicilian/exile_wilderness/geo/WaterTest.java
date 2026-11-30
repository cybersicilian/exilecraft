package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import java.util.List;
import org.junit.jupiter.api.Test;

class WaterTest {
    @Test
    void aTraceIsTheSameFromAnyStart() {
        // A diagonal band two cells wide: 8-neighbour fill keeps it one run.
        Flood.GridTest band = (x, z) -> Math.abs(x - z) <= 1 && x >= 0 && x < 300;
        Flood.Run a = Flood.fill(5, 5, band, 10000);
        Flood.Run b = Flood.fill(250, 249, band, 10000);
        assertTrue(a.closed());
        assertEquals(a.id(), b.id());
        assertArrayEquals(a.keys(), b.keys());
        assertEquals(900, a.size());
    }

    @Test
    void theCapStopsAnEndlessRun() {
        Flood.Run r = Flood.fill(0, 0, (x, z) -> true, 500);
        assertFalse(r.closed());
        assertEquals(500, r.size());
    }

    @Test
    void aRiverKeepsItsNameAlongItsCourse() {
        Geography g = GeoFixtures.geography(GeoFixtures.riverland());
        WaterBody up = g.waterAt(-1000, (int) (40 * Math.sin(-1000 / 150.0)));
        WaterBody down = g.waterAt(1400, (int) (40 * Math.sin(1400 / 150.0)));
        assertNotNull(up);
        assertEquals(WaterBody.Kind.RIVER, up.kind());
        assertEquals(up.name(), down.name());
        assertEquals(up.id(), down.id());
        assertNull(g.waterAt(0, 200), "dry land has no river");
    }

    @Test
    void aSmallPondIsALakeAndTheOpenSeaIsNot() {
        Terrain t = GeoFixtures.terrain((x, z) -> Math.hypot(x - 2000, z) < 60 || x < -3000 ? Ground.OCEAN : Ground.OPEN,
                (x, z) -> 64);
        Geography g = GeoFixtures.geography(t);
        WaterBody pond = g.waterAt(2000, 0);
        assertNotNull(pond);
        assertEquals(WaterBody.Kind.LAKE, pond.kind());
        assertTrue(pond.closed());
        assertNull(g.waterAt(-4000, 0), "the sea is not a named body");
    }

    @Test
    void aVillageOnARiverIsNamedForIt() {
        Geography g = GeoFixtures.geography(GeoFixtures.riverland());
        WaterBody river = g.nearest(300, 60, WaterBody.Kind.RIVER, 96);
        assertNotNull(river);
        List<String> names = g.settlementNames(300, 60);
        assertTrue(names.get(0).startsWith(river.stem()), names.get(0) + " on " + river.name());
        assertEquals(names, g.settlementNames(300, 60));
        assertTrue(names.size() > 3, "a few to step down to when one is taken");
    }

    @Test
    void landmarkTitlesTakeTheirSite() {
        Geography g = GeoFixtures.geography(GeoFixtures.riverland());
        Region r = g.regionAt(300, 60);
        boolean sawRegion = false;
        for (long h = 0; h < 40; h++) {
            String title = g.landmarkTitle("hedge_hut", 300, 60, "Ashwick", h);
            assertNotNull(title);
            assertFalse(title.contains("{"), title);
            sawRegion |= title.contains(r.name()) || title.contains(r.stem());
        }
        assertTrue(sawRegion);
        assertNull(g.landmarkTitle("cold_camp", 300, 60, "Ashwick", 0), "unlisted kinds keep their own names");
    }

    @Test
    void adoptedStructuresTakeTheirLabelAndRegion() {
        Geography g = GeoFixtures.geography(GeoFixtures.riverland());
        Region r = g.regionAt(500, 500);
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (long h = 0; h < 60; h++) {
            String t = g.landmarkTitle("adopted", 500, 500,
                    java.util.Map.of("own", "Stronghold of Aurex", "label", "Stronghold", "name", "Aurex"), h);
            assertNotNull(t);
            assertFalse(t.contains("{"), t);
            seen.add(t);
        }
        assertTrue(seen.contains("Stronghold of Aurex"), seen.toString());
        assertTrue(seen.contains("Stronghold " + r.kind().on + " " + r.name()), seen.toString());
    }
}
