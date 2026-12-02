package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.realm.world.Feature.Kind;
import com.cybersicilian.exile.rules.realm.world.Land;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The adapter on a whole seed's plan (SeededWorld: the overworld's real ring cells on its sphere, the shipped tuning,
 * the drainage plan solved to the world border): every region within 2,500 blocks of the Foundry, read in the history's
 * budget (a few seconds, off-thread), the same on a second world from the same seed.
 */
class RegionFeaturesOnASeedTest {
    private static final long SEED = 2027L;
    private static final int REACH = 2500;
    /** Generous against a busy machine; the history's own budget for this is a few seconds. */
    private static final long BUDGET_MS = 20_000;

    @Test
    void everyRegionRoundTheFoundryIsReadInTheHistorysBudget() {
        SeededWorld world = SeededWorld.of(SEED);
        long t0 = System.nanoTime();
        RegionFeatures features = new RegionFeatures(world.geography);
        List<Region> regions = world.geography.regionsWithin(0, 0, REACH);
        long regionsMs = (System.nanoTime() - t0) / 1_000_000;
        Map<Kind, Integer> kinds = new EnumMap<>(Kind.class);
        Map<Land.Crossing, Integer> crossings = new EnumMap<>(Land.Crossing.class);
        int links = 0;
        for (Region r : regions) {
            for (Feature f : features.features(r.key())) {
                kinds.merge(f.kind(), 1, Integer::sum);
            }
            for (RegionLink l : features.links(r.key())) {
                crossings.merge(l.crossing(), 1, Integer::sum);
                links++;
            }
        }
        long ms = (System.nanoTime() - t0) / 1_000_000;
        System.out.printf("Region features, seed %d, %d regions within %,d blocks of the Foundry: %,d ms (%,d of it "
                        + "building the regions; the drainage plan took %,d ms before), %d planned rivers in the world.%n"
                        + "  features by kind: %s%n  links by crossing: %s (%d in all)%n",
                SEED, regions.size(), REACH, ms, regionsMs, world.planMillis,
                PlannedRivers.of(world.geography).rivers().size(), kinds, crossings, links);
        assertTrue(ms < BUDGET_MS, ms + " ms");
        assertTrue(regions.size() >= 10, regions.size() + " regions");
        assertTrue(kinds.getOrDefault(Kind.RIVER, 0) > 0, "rivers round the Foundry: " + kinds);
        for (Region r : regions) {
            for (RegionLink l : features.links(r.key())) {
                RegionLink back = features.link(l.to(), l.from()).orElseThrow(() -> new AssertionError("one-way " + l));
                assertEquals(l.crossing(), back.crossing(), "both sides see the same crossing: " + l + " / " + back);
                assertEquals(l.x(), back.x());
                assertEquals(l.z(), back.z());
            }
        }

        // Same seed, same features: a second world made from scratch reads the same.
        SeededWorld again = SeededWorld.of(SEED);
        RegionFeatures second = new RegionFeatures(again.geography);
        for (Region r : world.geography.regionsWithin(0, 0, REACH / 2)) {
            assertEquals(features.features(r.key()), second.features(r.key()), "features of " + r.name());
            assertEquals(features.links(r.key()), second.links(r.key()), "links of " + r.name());
        }
    }
}
