package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.OreBodies;
import com.cybersicilian.exile_wilderness.geo.RegionOutline;
import com.cybersicilian.exile_wilderness.geo.SeedSource;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageGrid;
import com.cybersicilian.exile_wilderness.geo.drainage.LavaPlan;
import com.cybersicilian.exile_wilderness.world.OrePlanPlacement;
import com.cybersicilian.exile_wilderness.world.drainage.Drainage;
import com.cybersicilian.exile_wilderness.world.globe.Globes;
import com.cybersicilian.exile_wilderness.world.landmark.SpreadFinder;
import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import com.cybersicilian.exile_wilderness.world.rings.RingFilter;
import com.cybersicilian.exile_wilderness.world.rings.RingLayout;
import com.cybersicilian.exile_wilderness.world.rock.RockFilter;
import com.cybersicilian.exile_wilderness.world.wonder.WonderSites;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * What the game knows of a region at seed time beyond its terrain (#1674), as sources for the land survey
 * ({@code RegionFeatures}): no chunk is generated for any of it.
 *
 * <ul>
 *   <li><b>Planned features.</b> Every placed feature tried by {@code exile_wilderness:ore_plan}: the rich deposits
 *   (ORE, tagged with the ore) and the landforms it places (CAVE: a sinkhole, a sea cave, a painted shelter;
 *   VOLCANIC: a cinder cone, a fumarole field, mud pots). The table is read off the placed features themselves, so
 *   the history's odds, ring and rocks are the game's. A spot counts where the feature's ring and rock holds pass
 *   and the biome at the ground there generates it.</li>
 *   <li><b>Vents.</b> The lava plan's vents (VOLCANIC, tagged {@code vent}), when the world has lava streams.</li>
 *   <li><b>Structure starts.</b> The candidate chunks of every random-spread structure set that pass its placement,
 *   its radius band and its biome ({@link SpreadFinder#inCell}), surface structures only and sets spaced at least
 *   {@link #LEAST_SPACING} chunks apart. {@code exile_frontier:starfall_crater} reads as a CRATER; every other
 *   structure as a STRUCTURE tagged with its id, the pack's own ({@code exile_*}) with the rest (Ian, 2026-12-13:
 *   lore features adopt the pack's own structures too). The pack's come out of their own allowance
 *   ({@link #MOST_OWN}, the rarest set first), so its many wayside finds crowd out neither other mods' structures
 *   nor its own great places. Only a settlement ({@code exile_command:settlement_*}) is left out: it is a living
 *   town the game founds, not a place with a past. A set of several structures is read as its first whose biome
 *   fits, since which one a chunk rolls is the chunk's to decide; and a start the ground refuses (too steep, too
 *   wet) is still listed.</li>
 *   <li><b>Wonders.</b> The one-a-world places the site search stands ({@link WonderSites}: Olsyippius, the Mines of
 *   Thanok's pithead), each a STRUCTURE tagged with its structure id in the region its site lies in. A world whose
 *   wonders are not sited yet lists none.</li>
 * </ul>
 *
 * <p>The landmark sets ({@code exile_wilderness:landmark}) are not read here: they run the other way, standing their
 * copies on the history's own sites ({@code HistorySeats}), so reading them into the survey the history is made from
 * would turn in a circle.
 */
final class SeedSources {
    /** At most this many of each planned feature and of structure starts in one region, nearest its middle first. */
    private static final int MOST = 3, MOST_STARTS = 4;
    /** At most this many of the pack's own structure starts in one region, the rarest set first, then the nearest. */
    private static final int MOST_OWN = 4;
    /** The wonders the site search stands, by {@link WonderSites} id, and the structure each is adopted as. */
    private static final Map<String, String> WONDERS = Map.of(
            "olsyippius", "exile_wilderness:olsyippius",
            "thanok", "exile_wilderness:thanok_pithead");
    /** Structure sets closer-spaced than this many chunks are wayside finds, not sites with a past. */
    private static final int LEAST_SPACING = 12;
    private static final ResourceLocation STARFALL_CRATER =
            ResourceLocation.fromNamespaceAndPath("exile_frontier", "starfall_crater");

    private SeedSources() {
    }

    /** The overworld's sources, in the order their features are listed. Call once the drainage plan stands. */
    static List<SeedSource> of(ServerLevel level, Geography geo) {
        List<SeedSource> out = new ArrayList<>();
        try {
            out.add(planned(level, geo));
            out.add(vents(geo));
            out.add(starts(level, geo));
            out.add(wonders(geo));
        } catch (RuntimeException ex) {
            ExileWilderness.LOGGER.error("Land survey: the seed-time sources failed; the lands are read without them.", ex);
            return List.of();
        }
        return out;
    }

    /** One planned placed feature: its row in the plan, its holds, and itself (for the biome's say). */
    private record Planned(OreBodies.Deposit row, String ring, List<ResourceLocation> rocks, Holder<PlacedFeature> feature) {
    }

    private static SeedSource planned(ServerLevel level, Geography geo) {
        Map<String, Planned> byName = new HashMap<>();
        List<OreBodies.Deposit> table = new ArrayList<>();
        var registry = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
        List<Holder.Reference<PlacedFeature>> holders = new ArrayList<>(registry.holders().toList());
        holders.sort(Comparator.comparing(h -> h.key().location().toString()));
        for (Holder.Reference<PlacedFeature> h : holders) {
            OrePlanPlacement plan = null;
            String ring = null;
            List<ResourceLocation> rocks = List.of();
            for (PlacementModifier m : h.value().placement()) {
                if (m instanceof OrePlanPlacement p) {
                    plan = p;
                } else if (m instanceof RingFilter r) {
                    ring = r.from();
                } else if (m instanceof RockFilter r) {
                    rocks = r.rocks();
                }
            }
            Feature.Kind kind = plan == null ? null : kind(plan.readsAs());
            if (kind == null || byName.containsKey(plan.ore())) {
                continue;
            }
            OreBodies.Deposit row = new OreBodies.Deposit(kind, plan.ore(), plan.chance(), plan.globe());
            byName.put(plan.ore(), new Planned(row, ring, rocks, h));
            table.add(row);
        }
        RingLayout layout = level.getChunkSource().getGenerator().getBiomeSource() instanceof RingBiomeSource s ? s.layout() : null;
        BiomeSource biomes = level.getChunkSource().getGenerator().getBiomeSource();
        Climate.Sampler sampler = level.getChunkSource().getGeneratorState().randomState().sampler();
        long seed = level.getSeed();
        double radius = Globes.radius(level.dimension());
        ExileWilderness.LOGGER.info("Land survey: {} planned features read at seed time ({})", table.size(),
                table.stream().map(OreBodies.Deposit::ore).toList());
        return outline -> OreBodies.in(seed, table, outline, (name, x, z) -> {
            Planned p = byName.get(name);
            if (!geo.regions().keyAt(x, z).equals(outline.key())) {
                return false;
            }
            if (layout != null) {
                if (p.ring() != null && !layout.atOrBeyond(p.ring(), x, z)) {
                    return false;
                }
                if (!p.rocks().isEmpty() && layout.rock().on()
                        && !p.rocks().contains(layout.rock().of(layout, layout.cellAt(x, z)).id())) {
                    return false;
                }
            }
            Holder<Biome> biome = biomes.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(geo.terrain().height(x, z)),
                    QuartPos.fromBlock(z), sampler);
            return biome.value().getGenerationSettings().hasFeature(p.feature().value());
        }, MOST, radius);
    }

    private static Feature.Kind kind(String readsAs) {
        try {
            Feature.Kind k = Feature.Kind.valueOf(readsAs.toUpperCase(Locale.ROOT));
            return Set.of(Feature.Kind.ORE, Feature.Kind.CAVE, Feature.Kind.VOLCANIC, Feature.Kind.CRATER).contains(k) ? k : null;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /** The lava plan's vents: where each flow starts. No lava plan, no vents. */
    private static SeedSource vents(Geography geo) {
        Drainage.Planned planned = Drainage.now();
        Set<Long> seen = new LinkedHashSet<>();
        List<int[]> vents = new ArrayList<>();
        if (planned != null && planned.lava() != null) {
            LavaPlan lava = planned.lava().plan();
            DrainageGrid g = lava.drainage().grid();
            for (LavaPlan.Flow f : lava.flows()) {
                if (f.cells().length > 0 && seen.add((long) f.cells()[0])) {
                    int k = f.cells()[0];
                    vents.add(new int[] {(int) g.centre(g.col(k)), (int) g.centre(g.row(k))});
                }
            }
        }
        return outline -> {
            List<Feature> out = new ArrayList<>();
            if (outline.points().isEmpty()) {
                return out;
            }
            for (int[] v : vents) {
                if (out.size() < MOST && geo.regions().keyAt(v[0], v[1]).equals(outline.key())) {
                    out.add(new Feature(Feature.Kind.VOLCANIC, "", "vent", v[0], v[1]));
                }
            }
            return out;
        };
    }

    /** One structure set worth reading: its spread and the structures the history takes from it. */
    private record Spread(RandomSpreadStructurePlacement placement, List<Holder<Structure>> structures) {
    }

    private static SeedSource starts(ServerLevel level, Geography geo) {
        List<Spread> spreads = new ArrayList<>();
        List<Holder<StructureSet>> sets = new ArrayList<>(level.getChunkSource().getGeneratorState().possibleStructureSets());
        sets.sort(Comparator.comparing(h -> h.unwrapKey().map(k -> k.location().toString()).orElse("")));
        for (Holder<StructureSet> set : sets) {
            if (!(set.value().placement() instanceof RandomSpreadStructurePlacement spread) || spread.spacing() < LEAST_SPACING) {
                continue;
            }
            List<Holder<Structure>> take = new ArrayList<>();
            for (StructureSet.StructureSelectionEntry e : set.value().structures()) {
                ResourceLocation id = e.structure().unwrapKey().map(ResourceKey::location).orElse(null);
                if (id == null || e.structure().value().step() != GenerationStep.Decoration.SURFACE_STRUCTURES) {
                    continue;
                }
                if (!settlement(id)) {
                    take.add(e.structure());
                }
            }
            if (!take.isEmpty()) {
                spreads.add(new Spread(spread, take));
            }
        }
        ExileWilderness.LOGGER.info("Land survey: {} structure sets read at seed time", spreads.size());
        return outline -> {
            List<Feature> found = new ArrayList<>();
            if (outline.points().isEmpty()) {
                return found;
            }
            int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
            long sx = 0, sz = 0;
            for (RegionOutline.Point p : outline.points()) {
                x0 = Math.min(x0, p.x());
                z0 = Math.min(z0, p.z());
                x1 = Math.max(x1, p.x());
                z1 = Math.max(z1, p.z());
                sx += p.x();
                sz += p.z();
            }
            long mx = sx / outline.points().size(), mz = sz / outline.points().size();
            Map<String, Integer> spacingOf = new HashMap<>();   // the pack's own, by structure id: how rare its set is
            for (Spread s : spreads) {
                int spacing = s.placement().spacing();
                for (int gx = Math.floorDiv(x0 >> 4, spacing); gx <= Math.floorDiv(x1 >> 4, spacing); gx++) {
                    for (int gz = Math.floorDiv(z0 >> 4, spacing); gz <= Math.floorDiv(z1 >> 4, spacing); gz++) {
                        for (Holder<Structure> structure : s.structures()) {
                            ChunkPos c = SpreadFinder.inCell(level, s.placement(), structure, gx, gz);
                            if (c == null) {
                                continue;
                            }
                            int x = c.getMiddleBlockX(), z = c.getMiddleBlockZ();
                            if (geo.regions().keyAt(x, z).equals(outline.key())) {
                                ResourceLocation id = structure.unwrapKey().map(ResourceKey::location).orElseThrow();
                                if (own(id)) {
                                    spacingOf.merge(id.toString(), spacing, Math::max);
                                }
                                found.add(id.equals(STARFALL_CRATER) ? new Feature(Feature.Kind.CRATER, "", "starfall", x, z)
                                        : new Feature(Feature.Kind.STRUCTURE, "", id.toString(), x, z));
                            }
                            break;   // the set's first structure whose biome fits
                        }
                    }
                }
            }
            Comparator<Feature> nearest = Comparator
                    .comparingLong((Feature f) -> (f.x() - mx) * (f.x() - mx) + (f.z() - mz) * (f.z() - mz))
                    .thenComparing(Feature::tag).thenComparingInt(Feature::x).thenComparingInt(Feature::z);
            found.sort(nearest);
            // Every crater is the history's to strike; of other mods' structures, the nearest few; of the pack's
            // own, the rarest sets' first (a Sepulchre before a hay rick), and among those the nearest.
            List<Feature> out = new ArrayList<>();
            List<Feature> ours = new ArrayList<>();
            int starts = 0;
            for (Feature f : found) {
                if (f.is(Feature.Kind.CRATER)) {
                    out.add(f);
                } else if (spacingOf.containsKey(f.tag())) {
                    ours.add(f);
                } else if (starts++ < MOST_STARTS) {
                    out.add(f);
                }
            }
            ours.sort(Comparator.comparingInt((Feature f) -> -spacingOf.get(f.tag())).thenComparing(nearest));
            out.addAll(ours.subList(0, Math.min(MOST_OWN, ours.size())));
            out.sort(nearest);
            return out;
        };
    }

    /** One of the pack's own structures. */
    private static boolean own(ResourceLocation id) {
        return id.getNamespace().startsWith("exile_") && !id.equals(STARFALL_CRATER);
    }

    /** A settlement Exile Command founds: a living town, which the history does not adopt as a place with a past. */
    private static boolean settlement(ResourceLocation id) {
        return id.getNamespace().equals("exile_command") && id.getPath().startsWith("settlement_");
    }

    /** The wonders, each in the region its site lies in. Read when asked, since they are sited as the overworld loads. */
    private static SeedSource wonders(Geography geo) {
        return outline -> {
            List<Feature> out = new ArrayList<>();
            if (outline.points().isEmpty()) {
                return out;
            }
            for (String wonder : new java.util.TreeSet<>(WONDERS.keySet())) {
                WonderSites.site(wonder).ifPresent(site -> {
                    if (geo.regions().keyAt(site.x(), site.z()).equals(outline.key())) {
                        out.add(new Feature(Feature.Kind.STRUCTURE, "", WONDERS.get(wonder), site.x(), site.z()));
                    }
                });
            }
            return out;
        };
    }
}
