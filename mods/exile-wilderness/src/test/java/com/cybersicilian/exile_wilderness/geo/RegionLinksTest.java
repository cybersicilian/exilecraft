package com.cybersicilian.exile_wilderness.geo;

import static com.cybersicilian.exile_wilderness.geo.RegionFeaturesTest.regionsIn;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.realm.world.Feature.Kind;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile_wilderness.geo.RegionOutline.Step;
import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * The region graph (Regions.outline) and how neighbours meet (RegionCrossings): open ground, a ford, a bridge site, a
 * pass, a sea lane, each on a synthetic terrain built to hold it, on GeoFixtures' square cells.
 */
class RegionLinksTest {
    /** Every link between the regions in the box, each pair once (from the lower in RegionOutline.ORDER). */
    private static List<RegionLink> pairs(RegionFeatures rf, List<Region.Key> keys) {
        List<RegionLink> out = new ArrayList<>();
        for (Region.Key k : keys) {
            for (RegionLink l : rf.links(k)) {
                if (keys.contains(l.to()) && RegionOutline.ORDER.compare(k, l.to()) < 0) {
                    out.add(l);
                }
            }
        }
        return out;
    }

    @Test
    void theRegionGraphIsTheSameFromEitherSide() {
        Geography g = GeoFixtures.geography(RegionShapesTest.country());
        RegionFeatures rf = new RegionFeatures(g);
        List<Region.Key> keys = regionsIn(g, 4800, 9200, 12000, 10800);
        int borders = 0;
        for (Region.Key a : keys) {
            RegionOutline oa = rf.outline(a);
            assertFalse(oa.points().isEmpty(), "a region has ground: " + a);
            for (RegionOutline.Point p : oa.points()) {
                assertEquals(a, g.regions().keyAt(p.x(), p.z()), "every point of the outline is in its region");
            }
            for (Region.Key b : oa.neighbours()) {
                Set<Step> there = new HashSet<>();
                rf.outline(b).border(a).forEach(s -> there.add(new Step(s.ox(), s.oz(), s.ix(), s.iz())));
                assertEquals(new HashSet<>(oa.border(b)), there, a + " and " + b + " see one border");
                assertEquals(b, g.regions().keyAt(oa.border(b).get(0).ox(), oa.border(b).get(0).oz()));
                borders++;
            }
        }
        assertTrue(borders > keys.size(), borders + " borders over " + keys.size() + " regions");
    }

    @Test
    void levelLandMeetsOverOpenGroundAndTheShoreBySea() {
        Terrain t = GeoFixtures.terrain((x, z) -> x < 0 ? Ground.OCEAN : Ground.OPEN, (x, z) -> x < 0 ? 40 : 66);
        Geography g = GeoFixtures.geography(t);
        RegionFeatures rf = new RegionFeatures(g);
        List<Region.Key> keys = regionsIn(g, -1600, -2400, 2400, 2400);
        int open = 0;
        int sea = 0;
        for (RegionLink l : pairs(rf, keys)) {
            boolean wetA = g.region(l.from()).kind().water();
            boolean wetB = g.region(l.to()).kind().water();
            RegionLink back = rf.link(l.to(), l.from()).orElseThrow();
            assertEquals(l.crossing(), back.crossing());
            assertEquals(List.of(l.x(), l.z()), List.of(back.x(), back.z()), "one crossing, seen from both sides");
            if (!wetA && !wetB) {
                assertEquals(Land.Crossing.OPEN, l.crossing(), l.toString());
                assertEquals(Optional.empty(), l.feature());
                assertTrue(near(rf.outline(l.from()), l.x(), l.z()) && near(rf.outline(l.to()), l.x(), l.z()),
                        "an open crossing lies on the border: " + l);
                open++;
            } else if (wetA != wetB) {
                assertEquals(Land.Crossing.SEA, l.crossing(), l.toString());
                RegionLink fromLand = wetA ? back : l;
                Kind landing = rf.features(fromLand.from()).get(fromLand.feature().orElseThrow()).kind();
                assertTrue(landing == Kind.COAST || landing == Kind.HARBOUR, "a sea lane leaves from the shore: " + landing);
                sea++;
            }
        }
        assertTrue(open >= 3 && sea >= 2, open + " open, " + sea + " by sea");
    }

    private static double riverZ(double x) {
        return 10 * Math.sin(x / 200.0);
    }

    /** A river biome along z = riverZ(x), width blocks wide, through level open land. */
    private static Terrain riverBorder(int width) {
        return GeoFixtures.terrain((x, z) -> Math.abs(z - riverZ(x)) < width / 2.0 ? Ground.RIVER : Ground.OPEN,
                (x, z) -> 66);
    }

    @Test
    void aNarrowRiverOnTheBorderIsAFordAndAWideOneABridge() {
        for (int width : new int[] {6, 24}) {
            Geography g = GeoFixtures.geography(riverBorder(width));
            RegionFeatures rf = new RegionFeatures(g);
            Land.Crossing want = width <= FeatureTuning.DEFAULT.fordWidth() ? Land.Crossing.FORD : Land.Crossing.BRIDGE;
            int seen = 0;
            for (int x = -2400; x <= 2400; x += 320) {
                Region.Key north = g.regions().keyAt(x, 160);
                Region.Key south = g.regions().keyAt(x, -160);
                // Claims can cross a river: only a pair the river parts has it on their border.
                boolean parted = !north.equals(south) && rf.outline(north).points().stream().allMatch(p -> p.z() > riverZ(p.x()))
                        && rf.outline(south).points().stream().allMatch(p -> p.z() < riverZ(p.x()));
                Optional<RegionLink> link = parted ? rf.link(north, south) : Optional.empty();
                if (link.isEmpty()) {
                    continue;
                }
                RegionLink l = link.get();
                assertEquals(want, l.crossing(), width + " wide: " + l);
                assertTrue(Math.abs(l.z() - riverZ(l.x())) <= width / 2.0 + 2, "at the river: " + l);
                List<Feature> features = rf.features(north);
                Feature at = features.get(l.feature().orElseThrow());
                WaterBody river = g.waterAt(l.x(), l.z());
                if (want == Land.Crossing.FORD) {
                    assertEquals(new Feature(Kind.FORD, "", river.name(), l.x(), l.z()), at);
                    assertTrue(features.stream().anyMatch(f -> f.is(Kind.RIVER) && f.name().equals(river.name())),
                            "the land lists the river it fords: " + features);
                } else {
                    assertEquals(new Feature(Kind.BRIDGE, "", river.name(), l.x(), l.z()), at, "a bridge site on the river");
                    assertTrue(features.stream().anyMatch(f -> f.is(Kind.RIVER) && f.name().equals(river.name())),
                            "the land lists the river it bridges: " + features);
                }
                seen++;
            }
            assertTrue(seen >= 3, seen + " crossings over the " + width + "-block river");
        }
    }

    /** Rolling ground with hills 30 blocks high either way, its middle {@code over} blocks above the sea. */
    private static Terrain rolling(int over) {
        return GeoFixtures.terrain((x, z) -> Ground.OPEN,
                (x, z) -> 63 + over + (int) Math.round(30 * Math.sin(x / 97.0) * Math.cos(z / 113.0)));
    }

    @Test
    void aBorderOverHighRidgedGroundIsAPassAtItsLowestPoint() {
        Geography g = GeoFixtures.geography(rolling(75));
        RegionFeatures rf = new RegionFeatures(g);
        List<Region.Key> keys = regionsIn(g, -2000, -2000, 2000, 2000);
        int passes = 0;
        for (RegionLink l : pairs(rf, keys)) {
            assertTrue(g.region(l.from()).kind().high() && g.region(l.to()).kind().high(), "two high regions");
            List<Step> border = rf.outline(l.from()).border(l.to());
            int lo = Integer.MAX_VALUE;
            int hi = Integer.MIN_VALUE;
            for (Step s : border) {
                int h = g.terrain().height(s.midX(), s.midZ());
                lo = Math.min(lo, h);
                hi = Math.max(hi, h);
            }
            if (hi - lo < FeatureTuning.DEFAULT.saddle()) {
                assertEquals(Land.Crossing.OPEN, l.crossing(), "a level border is open: " + l);
                continue;
            }
            assertEquals(Land.Crossing.PASS, l.crossing(), l.toString());
            assertEquals(lo, g.terrain().height(l.x(), l.z()), "the pass is the border's lowest point");
            Feature pass = new Feature(Kind.PASS, "", "", l.x(), l.z());
            assertEquals(pass, rf.features(l.from()).get(l.feature().orElseThrow()));
            RegionLink back = rf.link(l.to(), l.from()).orElseThrow();
            assertEquals(pass, rf.features(l.to()).get(back.feature().orElseThrow()), "both lands hold the pass");
            passes++;
        }
        assertTrue(passes >= 5, passes + " passes");

        // The same hills down by the sea are no range, and a high plateau with no ridge has no pass.
        for (Terrain t : List.of(rolling(10), GeoFixtures.terrain((x, z) -> Ground.OPEN, (x, z) -> 63 + 80))) {
            Geography low = GeoFixtures.geography(t);
            RegionFeatures lf = new RegionFeatures(low);
            List<RegionLink> links = pairs(lf, regionsIn(low, -2000, -2000, 2000, 2000));
            assertFalse(links.isEmpty());
            links.forEach(l -> assertEquals(Land.Crossing.OPEN, l.crossing(), l.toString()));
        }
    }

    @Test
    void thePlansRiverOnABorderIsCrossedWhereItIsNarrowest() {
        Geography g = RegionFeaturesTest.Valleys.geography();
        RegionFeatures rf = new RegionFeatures(g);
        PlannedRivers rivers = PlannedRivers.of(g);
        int crossings = 0;
        for (RegionLink l : pairs(rf, regionsIn(g, -2800, -1200, 2600, 2400))) {
            if (l.crossing() != Land.Crossing.FORD && l.crossing() != Land.Crossing.BRIDGE) {
                continue;
            }
            Optional<PlannedRivers.Cut> cut = rivers.widest(l.x() - 2, l.z() - 2, l.x() + 2, l.z() + 2);
            double width = cut.map(PlannedRivers.Cut::width).orElse(0.0);
            boolean ford = width > 0 && width <= FeatureTuning.DEFAULT.fordWidth();
            if (width > 0) {
                assertEquals(ford ? Land.Crossing.FORD : Land.Crossing.BRIDGE, l.crossing(), l + " over " + width);
            }
            crossings++;
        }
        assertTrue(crossings >= 2, crossings + " river crossings between the valley's regions");
    }

    /** True when (x, z) lies within a lattice step of a point of the outline. */
    private static boolean near(RegionOutline o, int x, int z) {
        return o.points().stream().anyMatch(p -> Math.hypot(p.x() - x, p.z() - z) <= o.pitch());
    }
}
