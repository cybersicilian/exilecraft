package com.cybersicilian.exile_wilderness.world.worldmap;

import com.cybersicilian.exile_core.world.structure.StructureVetoes;
import com.cybersicilian.exile_wilderness.world.gazetteer.RegionTowns;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkPlacement;
import com.cybersicilian.exile_wilderness.world.places.DryLand;
import com.cybersicilian.exile_wilderness.world.rings.ShrineSite;
import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import com.cybersicilian.exile_wilderness.world.sea.BoundarySea;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.fml.ModList;

/**
 * Where the overworld's structures stand, predicted for the whole map without generating it: every structure set's
 * placement is replayed (random spread region by region, concentric rings, Exile's landmark circles), each placement
 * chunk is tested as chunk generation tests it (frequency, exclusion zones, Exile Core's structure vetoes: ring holds, the Foundry clearing), and the set's
 * structure is chosen by vanilla's weighted draw, each candidate kept only if its own start test passes: the one
 * generation runs (Structure.findValidGenerationPoint), with the structure's terrain checks (Moogs' no-liquid rule,
 * Exile's dry-ground search, a delegating structure's spawn condition, a mod's own config), the biome at its start,
 * and {@link DryLand}. A cheap biome test on the map's surface grid (the height at a site is its nearest sample's)
 * comes first, so only a plausible candidate runs the real one. The site is where its start stands. A jigsaw's pieces
 * are not assembled, so one that wouldn't fit still shows: the sites are a forecast. Sorted into settlements,
 * landmarks and other structures. A placement of another kind is counted and left out.
 */
public final class WorldMapPlaces {
    /** One structure the map shows: id, name, layer (settlement, landmark or structure) and the mod it comes from. */
    public record Kind(String id, String name, String layer, String mod) {
    }

    /** at holds (x, z, kind) triples, the block the site's start stands on. */
    public record Result(List<Kind> kinds, int[] at, List<RegionTowns.Founded> towns, Map<String, Integer> skipped) {
    }

    private static final Pattern SETTLEMENT = Pattern.compile("village|town|settlement|hamlet|steading");

    private final ChunkGeneratorStructureState state;
    private final WorldMapSampler.Source src;
    private final int radius;
    private final RegistryAccess registries;
    private final StructureTemplateManager templates;
    /** Structures whose own start test threw: the cheap test stands in for them (logged once each). */
    private final Set<String> failed = ConcurrentHashMap.newKeySet();
    private final Map<Holder<Structure>, Integer> kindIndex = new ConcurrentHashMap<>();
    private final List<Kind> kinds = new ArrayList<>();

    public WorldMapPlaces(ChunkGeneratorStructureState state, WorldMapSampler.Source src, int radius,
                          RegistryAccess registries, StructureTemplateManager templates) {
        this.state = state;
        this.src = src;
        this.radius = radius;
        this.registries = registries;
        this.templates = templates;
    }

    /** The surface heights the sites stand on (the map's own grid); set before run. */
    private WorldMapSampler.Result grid;

    public Result run(ExecutorService pool, WorldMapSampler.Result surface, List<RegionTowns.Founded> towns,
                      Consumer<String> progress) throws Exception {
        this.grid = surface;
        List<Holder<StructureSet>> sets = state.possibleStructureSets();
        progress.accept("World map: forecasting " + sets.size() + " structure sets");
        Map<String, Integer> skipped = new TreeMap<>();
        List<Future<List<int[]>>> jobs = new ArrayList<>();
        for (Holder<StructureSet> set : sets) {
            StructurePlacement placement = set.value().placement();
            if (placement instanceof RandomSpreadStructurePlacement || placement instanceof ConcentricRingsStructurePlacement
                    || placement instanceof LandmarkPlacement) {
                jobs.add(pool.submit(() -> sites(set)));
            } else {
                skipped.merge(String.valueOf(BuiltInRegistries.STRUCTURE_PLACEMENT.getKey(placement.type())), 1, Integer::sum);
            }
        }
        List<int[]> all = new ArrayList<>();
        int done = 0;
        for (Future<List<int[]>> f : jobs) {
            all.addAll(f.get());
            if (++done % Math.max(1, jobs.size() / 10) == 0) {
                progress.accept("World map: sites " + 100 * done / jobs.size() + "%");
            }
        }
        progress.accept("World map: land structures kept off water: " + DryLand.report());
        all.sort(Comparator.<int[]>comparingInt(a -> a[2]).thenComparingInt(a -> a[0]).thenComparingInt(a -> a[1]));
        int[] at = new int[all.size() * 3];
        for (int n = 0; n < all.size(); n++) {
            System.arraycopy(all.get(n), 0, at, n * 3, 3);
        }
        synchronized (kinds) {
            return new Result(List.copyOf(kinds), at, towns, skipped);
        }
    }

    /** One set's sites on the map. */
    private List<int[]> sites(Holder<StructureSet> set) {
        StructurePlacement placement = set.value().placement();
        BiomeSource source = src.generator().getBiomeSource();
        BoundarySea sea = source instanceof RingBiomeSource r ? r.sea() : BoundarySea.NONE;
        Climate.Sampler climate = src.random().sampler();
        List<int[]> out = new ArrayList<>();
        candidates(placement, c -> {
            int x = c.getMiddleBlockX();
            int z = c.getMiddleBlockZ();
            if (WorldMapSampler.onMap(src, sea, x, z) && placement.isStructureChunk(state, c.x, c.z)) {
                int[] site = choose(set.value().structures(), c, x, z, source, climate);
                if (site != null) {
                    site[2] = kindOf(set.value().structures().get(site[2]).structure(), placement);
                    out.add(site);
                }
            }
        });
        return out;
    }

    /** Every chunk the placement might use on the map, one at a time (a spacing-1 set has a million and a half). */
    private void candidates(StructurePlacement placement, Consumer<ChunkPos> each) {
        int reach = Math.floorDiv(radius, 16);
        if (placement instanceof RandomSpreadStructurePlacement spread) {
            int s = spread.spacing();
            long seed = state.getLevelSeed();
            for (int rz = Math.floorDiv(-reach, s); rz <= Math.floorDiv(reach, s); rz++) {
                for (int rx = Math.floorDiv(-reach, s); rx <= Math.floorDiv(reach, s); rx++) {
                    each.accept(spread.getPotentialStructureChunk(seed, rx * s, rz * s));
                }
            }
        } else if (placement instanceof ConcentricRingsStructurePlacement rings) {
            List<ChunkPos> ring = state.getRingPositionsFor(rings);
            if (ring != null) {
                ring.forEach(each);
            }
        } else {
            ((LandmarkPlacement) placement).positionsWithin(state, radius).forEach(each);
        }
    }

    /**
     * Vanilla's draw among a set's structures (ChunkGenerator.createStructures): the first that starts, as
     * {x, z, index of its entry}, or null.
     */
    private int[] choose(List<StructureSet.StructureSelectionEntry> entries, ChunkPos c, int x, int z,
                         BiomeSource source, Climate.Sampler climate) {
        int y = heightAt(x, z);
        if (entries.size() == 1) {
            int[] at = start(entries.get(0).structure(), c, x, y, z, source, climate);
            return at == null ? null : new int[] {at[0], at[1], 0};
        }
        List<StructureSet.StructureSelectionEntry> left = new ArrayList<>(entries);
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureSeed(state.getLevelSeed(), c.x, c.z);
        int total = 0;
        for (StructureSet.StructureSelectionEntry e : left) {
            total += e.weight();
        }
        while (!left.isEmpty()) {
            int roll = random.nextInt(total);
            int k = 0;
            for (StructureSet.StructureSelectionEntry e : left) {
                roll -= e.weight();
                if (roll < 0) {
                    break;
                }
                k++;
            }
            StructureSet.StructureSelectionEntry e = left.get(k);
            int[] at = start(e.structure(), c, x, y, z, source, climate);
            if (at != null) {
                return new int[] {at[0], at[1], entries.indexOf(e)};
            }
            left.remove(k);
            total -= e.weight();
        }
        return null;
    }

    /**
     * Where this structure would start in this chunk, {x, z}, or null: every structure veto (ring holds, the Foundry
     * clearing), the cheap biome test, then
     * the structure's own start test as generation runs it (DryLand included).
     */
    private int[] start(Holder<Structure> h, ChunkPos c, int x, int y, int z, BiomeSource source, Climate.Sampler climate) {
        Structure s = h.value();
        if (StructureVetoes.refuses(src.generator(), h, c)
                || (!fits(s, x, y, z, source, climate) && !ShrineSite.applies(s, source, registries))) {
            return null;
        }
        String id = h.unwrapKey().map(k -> k.location().toString()).orElse("unknown");
        if (failed.contains(id)) {
            return new int[] {x, z};
        }
        try {
            Optional<Structure.GenerationStub> stub = s.findValidGenerationPoint(new Structure.GenerationContext(
                    registries, src.generator(), source, src.random(), templates, state.getLevelSeed(), c,
                    src.heights(), s.biomes()::contains));
            return stub.map(p -> new int[] {p.position().getX(), p.position().getZ()}).orElse(null);
        } catch (RuntimeException ex) {
            if (failed.add(id)) {
                ExileWilderness.LOGGER.warn("World map: {}'s own start test failed off the game thread ({}); its sites "
                        + "use the biome test alone.", id, ex.toString());
            }
            return new int[] {x, z};
        }
    }

    /** The surface height at the grid sample nearest (x, z). */
    private int heightAt(int x, int z) {
        WorldMapSampler.Result g = grid;
        int i = Math.clamp(Math.round((x - g.origin()) / (float) g.step()), 0, g.size() - 1);
        int j = Math.clamp(Math.round((z - g.origin()) / (float) g.step()), 0, g.size() - 1);
        return g.height()[j * g.size() + i];
    }

    /** The biome at the site's surface may hold it; an underground structure may stand in any biome below. */
    private boolean fits(Structure s, int x, int y, int z, BiomeSource source, Climate.Sampler climate) {
        HolderSet<Biome> ok = s.biomes();
        if (ok.contains(source.getNoiseBiome(x >> 2, y >> 2, z >> 2, climate))) {
            return true;
        }
        if (s.step() == GenerationStep.Decoration.SURFACE_STRUCTURES) {
            return false;
        }
        for (int by = y - 32; by >= src.heights().getMinBuildHeight(); by -= 32) {
            if (ok.contains(source.getNoiseBiome(x >> 2, by >> 2, z >> 2, climate))) {
                return true;
            }
        }
        return false;
    }

    private int kindOf(Holder<Structure> structure, StructurePlacement placement) {
        Integer i = kindIndex.get(structure);
        if (i != null) {
            return i;
        }
        synchronized (kinds) {
            return kindIndex.computeIfAbsent(structure, h -> {
                String id = h.unwrapKey().map(k -> k.location().toString()).orElse("unknown:structure");
                String ns = id.substring(0, id.indexOf(':'));
                String layer = h.is(StructureTags.VILLAGE) || SETTLEMENT.matcher(id.substring(ns.length())).find()
                        ? "settlement" : placement instanceof LandmarkPlacement || ns.equals("exile_wilderness")
                        ? "landmark" : "structure";
                String mod = ModList.get().getModContainerById(ns).map(m -> m.getModInfo().getDisplayName()).orElse(ns);
                kinds.add(new Kind(id, WorldMapPage.pretty(id), layer, mod));
                return kinds.size() - 1;
            });
        }
    }
}
