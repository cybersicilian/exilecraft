package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import org.junit.jupiter.api.Test;

class SeaShapeTest {
    private static final int SIZE = 960;

    private static Terrain land(BiPredicate<Integer, Integer> isLand) {
        return GeoFixtures.terrain((x, z) -> isLand.test(x, z) ? Ground.OPEN : Ground.OCEAN, (x, z) -> 64);
    }

    private static RegionKind read(BiPredicate<Integer, Integer> isLand) {
        return SeaShape.DEFAULT.classify(land(isLand), 0, 0, SIZE);
    }

    @Test
    void noLandInReachIsTheDeeps() {
        assertEquals(RegionKind.DEEPS, read((x, z) -> false));
    }

    @Test
    void waterHeldOnMostSidesIsABay() {
        // A round basin 600 across the middle, opening east down a channel 400 wide.
        assertEquals(RegionKind.BAY, read((x, z) -> Math.hypot(x, z) > 600 && !(x > 0 && Math.abs(z) < 200)));
        assertEquals(RegionKind.BAY, read((x, z) -> Math.hypot(x, z) > 600), "a sea held all round is a bay too");
    }

    @Test
    void aNarrowWaterOpenAtBothEndsIsAStrait() {
        assertEquals(RegionKind.STRAIT, read((x, z) -> Math.abs(z) > 200));
        assertEquals(RegionKind.SEA, read((x, z) -> Math.abs(z) > 800), "too wide for a strait");
    }

    @Test
    void waterAmongScatteredIslandsIsASea() {
        // Four islands 300 round, 1,100 out to the north, east, south and west.
        int[][] isles = {{1100, 0}, {0, 1100}, {-1100, 0}, {0, -1100}};
        assertEquals(RegionKind.SEA, read((x, z) -> {
            for (int[] c : isles) {
                if (Math.hypot(x - c[0], z - c[1]) < 300) {
                    return true;
                }
            }
            return false;
        }));
    }

    @Test
    void theShapeReadingIsTunable() {
        SeaShape loose = SeaShape.parse(com.google.gson.JsonParser.parseString("{\"strait_width\": 2.0}").getAsJsonObject());
        assertEquals(2.0, loose.straitWidth());
        assertEquals(SeaShape.DEFAULT.rays(), loose.rays());
        assertEquals(RegionKind.STRAIT, loose.classify(land((x, z) -> Math.abs(z) > 800), 0, 0, SIZE));
        assertEquals(SeaShape.DEFAULT, SeaShape.parse(null));
    }

    @Test
    void openOceanRegionsAreNamedAsTheDeeps() {
        Geography g = GeoFixtures.geography(land((x, z) -> false));
        Region r = g.regionAt(0, 0);
        assertEquals(RegionKind.DEEPS, r.kind());
        assertTrue(r.kind().water());
        assertFalse(r.name().isBlank());
    }

    @Test
    void neighboursDoNotShareAStem() {
        Geography g = GeoFixtures.geography(GeoFixtures.riverland());
        List<Region> regions = g.regionsWithin(0, 0, 2500);
        Map<String, Region> byStem = new HashMap<>();
        int shared = 0;
        for (Region r : regions) {
            Region other = byStem.putIfAbsent(r.stem(), r);
            if (other != null && Math.abs(other.key().sx() - r.key().sx()) <= 2 && Math.abs(other.key().sz() - r.key().sz()) <= 2) {
                shared++;
            }
        }
        assertTrue(regions.size() > 10, "enough regions to tell: " + regions.size());
        assertEquals(0, shared, "neighbours sharing a stem among " + regions.size());
    }
}
