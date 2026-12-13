package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.realm.world.Feature.Kind;
import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageConfig;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageGrid;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import com.cybersicilian.exile_wilderness.geo.drainage.Watercourses;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * A region's features read off the world plan (RegionFeatures, FeatureReader), each kind on a synthetic terrain built
 * to hold it, on GeoFixtures' square cells.
 */
class RegionFeaturesTest {
    /** Every region with ground in the box, in RegionOutline.ORDER. */
    static List<Region.Key> regionsIn(Geography g, int x0, int z0, int x1, int z1) {
        Set<Region.Key> keys = new TreeSet<>(RegionOutline.ORDER);
        for (int x = x0; x <= x1; x += 160) {
            for (int z = z0; z <= z1; z += 160) {
                keys.add(g.regions().keyAt(x, z));
            }
        }
        return List.copyOf(keys);
    }

    static List<Feature> all(RegionFeatures rf, List<Region.Key> keys, Kind kind) {
        List<Feature> out = new ArrayList<>();
        keys.forEach(k -> rf.features(k).stream().filter(f -> f.is(kind)).forEach(out::add));
        return out;
    }

    /**
     * Two valleys falling east to the sea past x = 2,600: the main one along z = 0, and a tributary coming down from the
     * north-west along z = 1000 - x to meet it at (1000, 0). Each has a flat floor 120 blocks wide, sides rising 1 in
     * 10, and the land falls 1 in 50 toward the sea, so the drainage plan runs a river down each.
     */
    static final class Valleys {
        static final int MEET_X = 1000;

        static int height(int x, int z) {
            if (x > 2600) {
                return 40;
            }
            double main = Math.max(0, Math.abs(z) - 60) * 0.1;
            double trib = x <= MEET_X + 200 ? Math.max(0, Math.abs(x + z - MEET_X) / Math.sqrt(2) - 60) * 0.1 : main;
            return (int) Math.round(63 + 8 + (2600 - x) * 0.02 + Math.min(main, trib));
        }

        static final Terrain TERRAIN = GeoFixtures.terrain((x, z) -> height(x, z) < 62 ? Ground.OCEAN : Ground.OPEN,
                Valleys::height);
        static final Watercourses COURSES;

        static {
            DrainageConfig d = DrainageConfig.DEFAULT;
            DrainageGrid g = DrainageGrid.around(3000, d.cell(), 63, 2);
            for (int k = 0; k < g.cells(); k++) {
                g.surface()[k] = g.sink(k) ? 40 : height((int) g.centre(g.col(k)), (int) g.centre(g.row(k)));
            }
            COURSES = Watercourses.of(new Channel(DrainagePlan.solve(g, null, d), 42), d.riverArea());
        }

        static Geography geography() {
            return new Geography(1234L, GeoFixtures.grid(), TERRAIN, GeoFixtures.voices(),
                    Geography.Config.parse(GeoFixtures.json("overworld.json")), Runnable::run, () -> COURSES);
        }
    }

    @Test
    void theSameSeedGivesTheSameFeaturesAndLinks() {
        Terrain t = RegionShapesTest.country();
        RegionFeatures a = new RegionFeatures(GeoFixtures.geography(t));
        Geography g = GeoFixtures.geography(t);
        RegionFeatures b = new RegionFeatures(g);
        List<Region.Key> keys = regionsIn(g, 4800, 9200, 12000, 10800);
        int features = 0;
        for (Region.Key k : keys) {
            assertEquals(a.features(k), b.features(k), "features of " + k);
            assertEquals(a.links(k), b.links(k), "links of " + k);
            features += a.features(k).size();
        }
        assertTrue(keys.size() >= 8 && features >= keys.size(), keys.size() + " regions, " + features + " features");
    }

    @Test
    void aHighRegionHasItsNamedPeak() {
        Terrain t = GeoFixtures.terrain((x, z) -> Ground.OPEN, (x, z) -> 183 - (int) (Math.hypot(x - 500, z - 500) / 8));
        Geography g = GeoFixtures.geography(t);
        Region r = g.regionAt(500, 500);
        List<Feature> peaks = new RegionFeatures(g).features(r.key()).stream().filter(f -> f.is(Kind.PEAK)).toList();
        assertEquals(1, peaks.size());
        Feature p = peaks.get(0);
        assertEquals(r.peak().name(), p.name());
        assertEquals(r.peak().x(), p.x());
        assertEquals(r.peak().z(), p.z());
        assertTrue(Math.hypot(p.x() - 500, p.z() - 500) <= 16, p.toString());
    }

    @Test
    void aMarshIsFoundAtItsHeartAndNamedWhenTheRegionIsOne() {
        Terrain t = GeoFixtures.terrain((x, z) -> Math.hypot(x - 500, z - 500) < 400 ? Ground.MARSH : Ground.OPEN,
                (x, z) -> 64);
        Geography g = GeoFixtures.geography(t);
        RegionFeatures rf = new RegionFeatures(g);
        Region r = g.regionAt(500, 500);
        List<Feature> marsh = rf.features(r.key()).stream().filter(f -> f.is(Kind.MARSH)).toList();
        assertEquals(1, marsh.size());
        Feature m = marsh.get(0);
        assertTrue(Math.hypot(m.x() - 500, m.z() - 500) < 400, m.toString());
        assertEquals(r.kind() == RegionKind.MARSH ? r.name() : "", m.name());
        assertEquals(RegionKind.MARSH, r.kind(), "most of its ground is marsh");
        Region dry = g.regionAt(2600, -2600);
        assertTrue(rf.features(dry.key()).stream().noneMatch(f -> f.is(Kind.MARSH)), "no marsh on dry ground");
    }

    /** Open sea west of x = 0 with a beach, and a cove 100 blocks across at (400, 640), reached by a channel. */
    private static boolean cove(int x, int z) {
        return Math.hypot(x - 400, z - 640) < 100 || Math.abs(z - 640) < 28 && x >= -10 && x <= 400;
    }

    @Test
    void theCoastRunsAlongTheShoreAndAHarbourSitsInTheCove() {
        Terrain t = GeoFixtures.terrain((x, z) -> x < 0 || cove(x, z) ? Ground.OCEAN : x < 10 ? Ground.SHORE : Ground.OPEN,
                (x, z) -> x < 0 || cove(x, z) ? 40 : 66);
        Geography g = GeoFixtures.geography(t);
        RegionFeatures rf = new RegionFeatures(g);
        List<Region.Key> keys = regionsIn(g, 0, -2400, 1600, 3200);
        List<Feature> harbours = all(rf, keys, Kind.HARBOUR);
        assertFalse(harbours.isEmpty(), "a harbour in the cove");
        for (Feature h : harbours) {
            assertTrue(Math.hypot(h.x() - 400, h.z() - 640) < 200, "a harbour only in the cove: " + h);
        }
        Region straight = g.regionAt(160, -1600);
        List<Feature> coast = rf.features(straight.key()).stream().filter(f -> f.is(Kind.COAST)).toList();
        assertEquals(1, coast.size(), rf.features(straight.key()).toString());
        assertTrue(coast.get(0).x() < 100, "the coast's point is on the shore: " + coast.get(0));
        assertEquals(straight.kind() == RegionKind.COAST ? straight.name() : "", coast.get(0).name());
        Region inland = g.regionAt(1500, -1600);
        assertTrue(rf.features(inland.key()).stream().noneMatch(f -> f.is(Kind.COAST)), "no coast inland");
    }

    @Test
    void thePlansRiversGiveRiversFordsConfluencesAndFloodplains() {
        Geography g = Valleys.geography();
        RegionFeatures rf = new RegionFeatures(g);
        PlannedRivers rivers = PlannedRivers.of(g);
        assertTrue(rivers.rivers().size() >= 2, rivers.rivers().size() + " rivers");
        List<Region.Key> keys = regionsIn(g, -2800, -1200, 2600, 2400);

        Set<String> names = new TreeSet<>();
        rivers.rivers().forEach(r -> names.add(r.body().name()));
        List<Feature> riverFeatures = all(rf, keys, Kind.RIVER);
        assertFalse(riverFeatures.isEmpty());
        for (Feature f : riverFeatures) {
            assertTrue(names.contains(f.name()), "a river named as the place index names it: " + f);
            assertEquals(f.name(), g.nearest(f.x(), f.z(), WaterBody.Kind.RIVER, 64).name(), "the river at " + f);
        }

        // The tributary joins the main river where the valleys meet, and that region says so.
        assertFalse(rivers.joins().isEmpty(), "the tributary joins the main river");
        assertTrue(rivers.joins().stream().anyMatch(j -> Math.hypot(j.x() - Valleys.MEET_X, j.z()) < 300),
                rivers.joins().toString());
        for (PlannedRivers.Join j : rivers.joins()) {
            List<Feature> here = rf.features(g.regions().keyAt(j.x(), j.z()));
            String main = rivers.rivers().get(j.main()).body().name();
            assertTrue(here.contains(new Feature(Kind.CONFLUENCE, "", main, j.x(), j.z())), here.toString());
        }

        // Fords only where the channel is no wider than a ford.
        List<Feature> fords = all(rf, keys, Kind.FORD);
        assertFalse(fords.isEmpty(), "the rivers' upper reaches are fordable");
        for (Feature f : fords) {
            double width = width(rivers, f.x(), f.z());
            assertTrue(width <= FeatureTuning.DEFAULT.fordWidth(), f + " is " + width + " wide");
        }

        // Floodplains on the valley floors: low ground by a river (heights as the plan's surface holds them).
        SurfaceHeights heights = SurfaceHeights.of(g);
        List<Feature> plains = all(rf, keys, Kind.FLOODPLAIN);
        assertFalse(plains.isEmpty(), "the flat valley floors flood");
        for (Feature p : plains) {
            PlannedRivers.Vertex v = nearestVertex(rivers, p.x(), p.z());
            assertTrue(Math.hypot(v.x() - p.x(), v.z() - p.z()) <= FeatureTuning.DEFAULT.floodReach(), p + " far from " + v);
            assertTrue(heights.at(p.x(), p.z()) - v.level() <= FeatureTuning.DEFAULT.floodRise(), p + " high over " + v);
            assertTrue(Math.abs(heights.at(p.x(), p.z()) - Valleys.height(p.x(), p.z())) <= 2, "the plan's surface is the land");
        }
    }

    @Test
    void aSiteFindsTheFeatureItSitsOn() {
        Geography g = Valleys.geography();
        RegionFeatures rf = new RegionFeatures(g);
        Region.Key at = null;
        Feature ford = null;
        for (Region.Key k : regionsIn(g, -2800, -1200, 2600, 2400)) {
            for (Feature f : rf.features(k)) {
                if (ford == null && f.is(Kind.FORD)) {
                    at = k;
                    ford = f;
                }
            }
        }
        assertTrue(ford != null, "a ford to stand on");
        List<Feature> features = rf.features(at);
        int fordIndex = features.indexOf(ford);
        assertEquals(Optional.of(fordIndex), rf.featureAt(at, ford.x() + 3, ford.z() - 2, 16), "the ford beats its river");
        assertEquals(Optional.of(fordIndex), rf.featureAt(features, ford.x(), ford.z(), 8), "by the features' points alone");
        Optional<Integer> river = rf.featureAt(at, ford.x(), ford.z(), 16, Set.of(Kind.RIVER));
        assertTrue(river.isPresent() && features.get(river.get()).is(Kind.RIVER), "asked for a river, the ford's river");

        // Anywhere along the river, away from every point feature: the river (or the floodplain beside it).
        Region.Key region = at;
        List<PlannedRivers.Vertex> along = PlannedRivers.of(g).rivers().stream().flatMap(r -> r.vertices().stream())
                .filter(v -> g.regions().keyAt(v.x(), v.z()).equals(region))
                .filter(v -> features.stream().filter(f -> !STRETCHES.contains(f.kind()))
                        .allMatch(f -> Math.hypot(f.x() - v.x(), f.z() - v.z()) > 64))
                .toList();
        assertFalse(along.isEmpty(), "a stretch of river in " + region + " clear of its points: " + features);
        PlannedRivers.Vertex v = along.get(along.size() / 2);
        Optional<Integer> found = rf.featureAt(region, v.x(), v.z(), 16);
        assertTrue(found.isPresent() && STRETCHES.contains(features.get(found.get()).kind()), "on the river at " + v);
        assertTrue(rf.featureAt(region, v.x(), v.z(), 16, Set.of(Kind.RIVER)).isPresent());

        // High on the valley side, nothing.
        Region high = g.regionAt(-2000, -1100);
        assertEquals(Optional.empty(), rf.featureAt(high.key(), -2000, -1100, 16), rf.features(high.key()).toString());
    }

    private static final Set<Kind> STRETCHES = Set.of(Kind.RIVER, Kind.FLOODPLAIN, Kind.COAST, Kind.MARSH);

    /** The width of the plan's river at its vertex nearest (x, z). */
    private static double width(PlannedRivers rivers, int x, int z) {
        return nearestVertex(rivers, x, z).width();
    }

    private static PlannedRivers.Vertex nearestVertex(PlannedRivers rivers, int x, int z) {
        return rivers.rivers().stream().flatMap(r -> r.vertices().stream())
                .min((a, b) -> Double.compare(Math.hypot(a.x() - x, a.z() - z), Math.hypot(b.x() - x, b.z() - z)))
                .orElseThrow();
    }
}
