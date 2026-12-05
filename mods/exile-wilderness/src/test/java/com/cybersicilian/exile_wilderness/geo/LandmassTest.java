package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class LandmassTest {
    /**
     * An archipelago in open sea: an island 3 by 4 km west of the middle, cut by a river; an island of about
     * 0.28 km2 at (2000, 0) and a second one 400 blocks of sea east of it; and a skerry 30 round at (2000, 1000),
     * between the coarse grid's points.
     */
    static Terrain archipelago() {
        return GeoFixtures.terrain((x, z) -> {
            if (x > -5000 && x < -2000 && Math.abs(z) < 2000) {
                return Math.abs(z - 100) < 6 ? Ground.RIVER : Ground.WOOD;
            }
            if (Math.hypot(x - 2000, z) < 300 || Math.hypot(x - 2900, z) < 200) {
                return Ground.OPEN;
            }
            return Math.hypot(x - 2032, z - 1032) < 15 ? Ground.SHORE : Ground.OCEAN;
        }, (x, z) -> 66);
    }

    private static final Geography G = GeoFixtures.geography(archipelago());

    @Test
    void anIslandIsOnePieceWithOneName() {
        Landmass a = G.landAt(2000, 0);
        assertNotNull(a);
        assertEquals(a.key(), G.landAt(2000, 280).key());
        assertEquals(a.key(), G.landAt(1730, -60).key());
        assertEquals(a.name(), G.landAt(2200, 100).name());
        assertTrue(a.closed());
        assertTrue(a.contains(a.x(), a.z()), "its label stands on it");
        assertEquals("islet", a.size().form(), a.km2() + " km2");
        assertNull(G.landAt(2500, 0), "the sea between is no land");
    }

    @Test
    void holdsKnowsTheRegionAndLandAPointLiesIn() {
        String land = "land:" + G.landAt(2000, 0).key();
        assertTrue(G.holds(land, 2200, 100), "elsewhere on the same island");
        assertFalse(G.holds(land, 2900, 0), "the island across the strait");
        assertFalse(G.holds(land, 2500, 0), "the sea");
        String region = "region:" + G.regionAt(2000, 0).key().id();
        assertTrue(G.holds(region, 2000, 0));
        assertFalse(G.holds(region, -4000, 600), "another region");
        assertFalse(G.holds("village@2000", 2000, 0), "only regions and lands");
    }

    @Test
    void theSeaPartsLandButRiversDoNot() {
        assertNotEquals(G.landAt(2000, 0).key(), G.landAt(2900, 0).key());
        Landmass north = G.landAt(-4000, 600);
        Landmass south = G.landAt(-4000, -600);
        assertEquals(north.key(), south.key(), "a river doesn't cut the land in two");
        assertEquals("island", north.size().form(), north.km2() + " km2");
    }

    @Test
    void aSkerryBetweenTheGridPointsIsFoundOnTheFineGrid() {
        Landmass rock = G.landAt(2032, 1032);
        assertNotNull(rock);
        assertEquals("skerry", rock.size().form());
        assertEquals(G.config().land().isletStep(), rock.step());
        assertEquals(rock.key(), G.landAt(2040, 1040).key());
    }

    @Test
    void namesArePureAndUseTheirSizesForms() {
        Geography again = GeoFixtures.geography(archipelago());
        for (int[] p : new int[][] {{2000, 0}, {2900, 0}, {-4000, 600}, {2032, 1032}}) {
            Landmass a = G.landAt(p[0], p[1]);
            Landmass b = again.landAt(p[0], p[1]);
            assertEquals(a.name(), b.name());
            assertFalse(a.name().isBlank());
            assertFalse(a.name().contains("%s"), a.name());
            Voice v = G.voices().get(a.voice());
            Voice forms = v.hasForm(a.size().form()) ? v : G.voices().fallback();
            List<String> could = new ArrayList<>();
            for (String f : forms.forms().get(a.size().form())) {
                could.add(Voice.apply(f, a.stem()));
            }
            assertTrue(could.contains(a.name()), a.name() + " not one of " + could);
        }
    }

    @Test
    void theSizeLadderClimbs() {
        Landmass.Config c = Landmass.Config.DEFAULT;
        assertEquals("skerry", c.sizeOf(0.01).form());
        assertEquals("islet", c.sizeOf(0.2).form());
        assertEquals("isle", c.sizeOf(1).form());
        assertEquals("island", c.sizeOf(10).form());
        assertEquals("land", c.sizeOf(40).form());
        assertEquals("land", c.sizeOf(4000).form());
        Landmass.Config shipped = G.config().land();
        assertEquals(c.sizes().size(), shipped.sizes().size());
    }

    @Test
    void landWithinListsTheIslandsRound() {
        Set<String> names = G.landWithin(2400, 0, 1200).stream().map(Landmass::name).collect(Collectors.toSet());
        assertTrue(names.contains(G.landAt(2000, 0).name()), names.toString());
        assertTrue(names.contains(G.landAt(2900, 0).name()), names.toString());
    }

    @Test
    void landNowNeverWaits() {
        List<Runnable> queued = new ArrayList<>();
        Geography g = new Geography(1234L, GeoFixtures.grid(), archipelago(), GeoFixtures.voices(),
                Geography.Config.parse(GeoFixtures.json("overworld.json")), queued::add);
        assertTrue(g.landNow(2000, 0).isEmpty());
        assertFalse(queued.isEmpty());
        queued.forEach(Runnable::run);
        assertEquals(G.landAt(2000, 0).name(), g.landNow(2000, 0).orElseThrow().name());
        assertTrue(g.landNow(2500, 0).isEmpty(), "nothing on the sea");
    }

    @Test
    void landmarksCanBeTitledByTheirLand() {
        Landmass l = G.landAt(2000, 0);
        boolean saw = false;
        for (long h = 0; h < 40; h++) {
            String t = G.landmarkTitle("observatory", 2000, 0, "Ashwick", h);
            assertNotNull(t);
            assertFalse(t.contains("{"), t);
            saw |= t.contains(l.name());
        }
        assertTrue(saw, "some observatory takes " + l.name());
    }
}
