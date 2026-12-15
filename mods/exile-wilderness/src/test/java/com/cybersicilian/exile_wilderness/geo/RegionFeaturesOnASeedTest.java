package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.realm.world.Feature.Kind;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile_wilderness.world.OrePlan;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.TreeMap;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * The adapter on a whole seed's plan (SeededWorld: the overworld's real ring cells on its sphere, the shipped tuning,
 * the drainage plan solved to the world border): every region within 2,500 blocks of the Foundry reads the same both
 * ways and the same on a second world from the same seed. The history's budget (a few seconds, off-thread) is a
 * wall-clock check, so it is tagged {@code timing} and runs in {@code timingTest}, not in {@code build}: a loaded
 * machine must not fail the build (#2954).
 */
class RegionFeaturesOnASeedTest {
    private static final long SEED = 2027L;
    private static final int REACH = 2500;
    /** Far enough out to hold a band of the Frontier, where the deposits begin. */
    private static final int ORE_REACH = 4000;
    /** Generous against a busy machine; the history's own budget for this is a few seconds. */
    private static final long BUDGET_MS = 20_000;

    /** One read of every region round the Foundry: what it found and how long it took. */
    private record Read(RegionFeatures features, List<Region> regions, Map<Kind, Integer> kinds, long ms) {}

    private static Read read(SeededWorld world) {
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
        return new Read(features, regions, kinds, ms);
    }

    @Test
    void everyRegionRoundTheFoundryReadsTheSameBothWaysAndOnASecondWorld() {
        SeededWorld world = SeededWorld.of(SEED);
        Read read = read(world);
        RegionFeatures features = read.features();
        assertTrue(read.regions().size() >= 10, read.regions().size() + " regions");
        assertTrue(read.kinds().getOrDefault(Kind.RIVER, 0) > 0, "rivers round the Foundry: " + read.kinds());
        for (Region r : read.regions()) {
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

    /**
     * The seed-time sources (#1674) on a whole seed's plan: the ore table's deposits and the landforms read as cave
     * mouths and volcanic ground, from the same plan the game places them by. Each kind is printed with its count, and
     * every listed spot is where {@link OrePlan} tries that feature in its chunk, inside its region and its ring.
     * Structure starts and the lava plan's vents need the game (structure sets, biomes), so they are not read here.
     */
    @Test
    void oreBodiesAndCaveMouthsAreListedPerKindWhereThePlanTriesThem() {
        SeededWorld world = SeededWorld.of(SEED);
        Map<String, String> ring = new HashMap<>();
        List<OreBodies.Deposit> table = new ArrayList<>();
        for (JsonElement e : GeoFixtures.read(Path.of("../../datapacks/exile-ores/data/exile_ores/ore_table.json"))
                .getAsJsonArray("deposits")) {
            JsonObject d = e.getAsJsonObject();
            table.add(new OreBodies.Deposit(d.get("name").getAsString(), d.get("rarity").getAsInt()));
            ring.put(d.get("name").getAsString(), d.get("ring").getAsString());
        }
        // The planned landforms, as mods/exile-wilderness/tools/gen_microbiomes.py writes them (name, chance, ring).
        Object[][] landforms = {{Kind.CAVE, "sinkhole", 150, "frontier"}, {Kind.CAVE, "sea_cave", 40, ""},
                {Kind.CAVE, "painted_shelter", 150, ""}, {Kind.VOLCANIC, "cinder_cone", 160, "settling"},
                {Kind.VOLCANIC, "fumarole_field", 60, "hardlands"}, {Kind.VOLCANIC, "mud_pots", 70, "settling"}};
        Map<String, Integer> chance = new HashMap<>();
        table.forEach(d -> chance.put(d.ore(), d.chance()));
        for (Object[] l : landforms) {
            table.add(new OreBodies.Deposit((Kind) l[0], (String) l[1], (Integer) l[2], true));
            ring.put((String) l[1], (String) l[3]);
            chance.put((String) l[1], (Integer) l[2]);
        }
        Geography geo = world.geography;
        double radius = world.cells.sphereRadius();
        SeedSource source = outline -> OreBodies.in(SEED, table, outline, (name, x, z) ->
                geo.regions().keyAt(x, z).equals(outline.key())
                        && (ring.get(name).isEmpty() || world.cells.atOrBeyond(ring.get(name), x, z)), 3, radius);
        RegionFeatures features = new RegionFeatures(geo, List.of(source));
        RegionFeatures plain = new RegionFeatures(geo);

        long t0 = System.nanoTime();
        Map<Kind, Integer> kinds = new EnumMap<>(Kind.class);
        Map<String, Integer> tags = new TreeMap<>();
        List<Region> regions = geo.regionsWithin(0, 0, ORE_REACH);
        for (Region r : regions) {
            List<Feature> fs = features.features(r.key());
            for (Feature f : fs) {
                kinds.merge(f.kind(), 1, Integer::sum);
                if (!f.is(Kind.ORE) && !f.is(Kind.CAVE) && !f.is(Kind.VOLCANIC)) {
                    continue;
                }
                tags.merge(f.kind() + ":" + f.tag(), 1, Integer::sum);
                assertEquals(r.key(), geo.regions().keyAt(f.x(), f.z()), f + " lies in its region");
                boolean thinned = !f.is(Kind.ORE);
                OptionalLong at = OrePlan.at(SEED, f.tag(), chance.get(f.tag()), thinned ? radius : 0, f.x() >> 4, f.z() >> 4);
                assertTrue(at.isPresent(), "the plan tries " + f);
                assertEquals(f.x(), (int) (at.getAsLong() >> 32), "x of " + f);
                assertEquals(f.z(), (int) at.getAsLong(), "z of " + f);
                assertTrue(ring.get(f.tag()).isEmpty() || world.cells.atOrBeyond(ring.get(f.tag()), f.x(), f.z()), f + " in its ring");
            }
            // The sources only add: the region's own features, and its links' crossings, read as they did without.
            List<Feature> own = plain.features(r.key());
            assertTrue(fs.containsAll(own), "the region's own features stay: " + r.name());
            assertEquals(plain.links(r.key()).stream().map(RegionLink::crossing).toList(),
                    features.links(r.key()).stream().map(RegionLink::crossing).toList(), "links of " + r.name());
        }
        System.out.printf("Seed-time sources, seed %d, %d regions within %,d blocks of the Foundry, %,d ms:%n"
                        + "  features by kind: %s%n  planned features by tag: %s%n",
                SEED, regions.size(), ORE_REACH, (System.nanoTime() - t0) / 1_000_000, kinds, tags);
        assertTrue(kinds.getOrDefault(Kind.ORE, 0) > 0, "ore bodies round the Foundry: " + kinds);
        assertTrue(kinds.getOrDefault(Kind.CAVE, 0) > 0, "cave mouths round the Foundry: " + kinds);

        // The same seed lists the same, on a second world made from scratch.
        RegionFeatures second = new RegionFeatures(SeededWorld.of(SEED).geography, List.of(source));
        for (Region r : geo.regionsWithin(0, 0, REACH / 2)) {
            assertEquals(features.features(r.key()), second.features(r.key()), "features of " + r.name());
        }
    }

    /** Wall-clock, so out of {@code build}: run it on a quiet machine with {@code :exile-wilderness:timingTest}. */
    @Test
    @Tag("timing")
    void everyRegionRoundTheFoundryIsReadInTheHistorysBudget() {
        Read read = read(SeededWorld.of(SEED));
        assertTrue(read.ms() < BUDGET_MS, read.ms() + " ms");
    }
}
