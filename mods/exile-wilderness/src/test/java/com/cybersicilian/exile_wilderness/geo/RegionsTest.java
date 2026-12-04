package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.geo.RegionKind.Sample;
import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RegionsTest {
    private final Cells cells = GeoFixtures.grid();
    private final Regions regions = new Regions(42L, cells, 960, 9);

    @Test
    void aRegionIsWholeCellsInOneRing() {
        for (int x = -4000; x < 4000; x += 37) {
            for (int z = -4000; z < 4000; z += 41) {
                Region.Key k = regions.keyAt(x, z);
                long cell = cells.cellAt(x, z);
                assertEquals(cells.ringOf(cell), k.ring());
                double[] c = cells.centre(cell);
                assertEquals(regions.keyAt((int) c[0], (int) c[1]), k, "every column of a cell is in the cell's region");
            }
        }
    }

    @Test
    void regionsAreAboutAKilometreAcross() {
        Set<Region.Key> keys = new HashSet<>();
        for (int x = -2880; x < 2880; x += 32) {
            for (int z = -2880; z < 2880; z += 32) {
                keys.add(regions.keyAt(x, z));
            }
        }
        // 5,760 blocks square over 960-block sites is 36 sites; ring borders split some of them.
        assertTrue(keys.size() >= 30 && keys.size() <= 80, keys.size() + " regions");
    }

    @Test
    void buildingIsDeterministicAndNamed() {
        Terrain t = GeoFixtures.terrain((x, z) -> Ground.WOOD, (x, z) -> 72);
        Voices voices = GeoFixtures.voices();
        Region.Key k = regions.keyAt(300, 300);
        Region a = regions.build(k, t, voices);
        Region b = new Regions(42L, cells, 960, 9).build(k, t, voices);
        assertEquals(a, b);
        assertEquals(RegionKind.WOOD, a.kind());
        assertEquals("settler", a.voice());
        assertTrue(a.name().contains(a.stem()), a.name());
        assertNull(a.peak());
    }

    @Test
    void highGroundGetsANamedPeakAtItsTop() {
        // A single hill at (500, 500), 120 blocks over the sea.
        Terrain t = GeoFixtures.terrain((x, z) -> Ground.OPEN,
                (x, z) -> 183 - (int) (Math.hypot(x - 500, z - 500) / 8));
        Region r = regions.build(regions.keyAt(500, 500), t, GeoFixtures.voices());
        assertTrue(r.kind().high(), r.kind().toString());
        assertNotNull(r.peak());
        assertTrue(Math.hypot(r.peak().x() - 500, r.peak().z() - 500) <= 16, r.peak().toString());
    }

    @Test
    void keyNowWaitsForNothingAndAgreesWithKeyAt() {
        java.util.List<Runnable> queued = new ArrayList<>();
        Geography g = new Geography(1234L, cells, GeoFixtures.riverland(), GeoFixtures.voices(),
                Geography.Config.parse(GeoFixtures.json("overworld.json")), queued::add);
        assertTrue(g.keyNow(500, 700).isEmpty(), "unknown country answers at once, empty");
        assertEquals(1, queued.size());
        assertTrue(g.keyNow(500, 700).isEmpty());
        assertEquals(1, queued.size(), "one piece of work per cell, however often asked");
        queued.forEach(Runnable::run);
        assertEquals(g.regions().keyAt(500, 700), g.keyNow(500, 700).orElseThrow());
    }

    @Test
    void settlementNamesNowNeverWaits() {
        List<Runnable> queued = new ArrayList<>();
        Geography g = new Geography(1234L, cells, GeoFixtures.riverland(), GeoFixtures.voices(),
                Geography.Config.parse(GeoFixtures.json("overworld.json")), queued::add);
        assertTrue(g.settlementNamesNow(300, 60).isEmpty(), "a new place answers at once, empty");
        assertEquals(1, queued.size());
        assertTrue(g.settlementNamesNow(300, 60).isEmpty());
        assertEquals(1, queued.size(), "one piece of work per place, however often asked");
        while (!queued.isEmpty()) {
            queued.remove(0).run();
        }
        assertEquals(g.settlementNames(300, 60), g.settlementNamesNow(300, 60));
    }

    @Test
    void kindsReadOffTheTerrain() {
        assertEquals(RegionKind.SEA, classify(Ground.OCEAN, 8, Ground.OPEN, 2, 63));
        assertEquals(RegionKind.COAST, classify(Ground.OCEAN, 3, Ground.OPEN, 7, 66));
        assertEquals(RegionKind.RANGE, classify(Ground.PEAK, 5, Ground.OPEN, 5, 120));
        assertEquals(RegionKind.FELLS, classify(Ground.OPEN, 10, Ground.OPEN, 0, 115));
        assertEquals(RegionKind.SNOWFIELD, classify(Ground.SNOW, 5, Ground.OPEN, 5, 70));
        assertEquals(RegionKind.WASTE, classify(Ground.DRY, 5, Ground.OPEN, 5, 70));
        assertEquals(RegionKind.MARSH, classify(Ground.MARSH, 4, Ground.WOOD, 6, 64));
        assertEquals(RegionKind.VALE, classify(Ground.RIVER, 1, Ground.OPEN, 9, 70));
        assertEquals(RegionKind.WOOD, classify(Ground.WOOD, 6, Ground.OPEN, 4, 70));
        assertEquals(RegionKind.DOWNS, classify(Ground.OPEN, 10, Ground.OPEN, 0, 70));
        // High ground is fells only where it is open: wooded, a forest; cut by a river, a vale.
        assertEquals(RegionKind.WOOD, classify(Ground.WOOD, 6, Ground.OPEN, 4, 115));
        assertEquals(RegionKind.VALE, classify(Ground.RIVER, 1, Ground.OPEN, 9, 115));
    }

    @Test
    void reliefAloneIsHillsNotFells() {
        // Rolling ground (60 blocks of rise and fall) that is not high: hills, where it used to be fells.
        List<Sample> s = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            s.add(new Sample(i, 0, i % 2 == 0 ? 90 : 150, Ground.OPEN));
        }
        assertEquals(RegionKind.FELLS, RegionKind.classify(s, 63), "mean 120: high, open ground");
        s.clear();
        for (int i = 0; i < 10; i++) {
            s.add(new Sample(i, 0, i == 0 ? 130 : 66, Ground.OPEN));
        }
        assertEquals(RegionKind.HILLS, RegionKind.classify(s, 63));
        s.replaceAll(x -> new Sample(x.x(), x.z(), x.height(), x.x() < 5 ? Ground.WOOD : Ground.OPEN));
        assertEquals(RegionKind.WOOD, RegionKind.classify(s, 63), "cover is what you see");
    }

    private static RegionKind classify(Ground a, int na, Ground b, int nb, int height) {
        List<Sample> s = new ArrayList<>();
        for (int i = 0; i < na; i++) {
            s.add(new Sample(i, 0, height, a));
        }
        for (int i = 0; i < nb; i++) {
            s.add(new Sample(i, 1, height, b));
        }
        return RegionKind.classify(s, 63);
    }
}
