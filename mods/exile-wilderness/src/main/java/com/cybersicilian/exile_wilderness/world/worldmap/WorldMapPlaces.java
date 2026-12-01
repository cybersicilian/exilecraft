package com.cybersicilian.exile_wilderness.world.worldmap;

import com.cybersicilian.exile_wilderness.world.gazetteer.RegionTowns;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkPlacement;
import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import com.cybersicilian.exile_wilderness.world.sea.BoundarySea;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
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
import net.neoforged.fml.ModList;

/**
 * Where the overworld's structures stand, predicted for the whole map without generating it, on the surface grid the
 * map has already sampled (the height at a site is its nearest sample's): every structure set's placement is replayed (random spread region by region, concentric rings, Exile's landmark circles), each placement
 * chunk is tested as chunk generation tests it (frequency, exclusion zones), and the set's structure is chosen by
 * vanilla's weighted draw, each candidate kept only if the biome at the site is one it may stand in. Generation can
 * still turn a few down (a jigsaw that doesn't fit, a mod's own terrain check), so the sites are a forecast. Sorted
 * into settlements, landmarks and other structures. A placement of another kind is counted and left out.
 */
public final class WorldMapPlaces {
    /** One structure the map shows: id, name, layer (settlement, landmark or structure) and the mod it comes from. */
    public record Kind(String id, String name, String layer, String mod) {
    }

    /** at holds (x, z, kind) triples, the site's block at the chunk's middle. */
    public record Result(List<Kind> kinds, int[] at, List<RegionTowns.Founded> towns, Map<String, Integer> skipped) {
    }

    private static final Pattern SETTLEMENT = Pattern.compile("village|town|settlement|hamlet|steading");

    private final ChunkGeneratorStructureState state;
    private final WorldMapSampler.Source src;
    private final int radius;
    private final Map<Holder<Structure>, Integer> kindIndex = new ConcurrentHashMap<>();
    private final List<Kind> kinds = new ArrayList<>();

    public WorldMapPlaces(ChunkGeneratorStructureState state, WorldMapSampler.Source src, int radius) {
        this.state = state;
        this.src = src;
        this.radius = radius;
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
                Holder<Structure> pick = choose(set.value().structures(), c, x, z, source, climate);
                if (pick != null) {
                    out.add(new int[] {x, z, kindOf(pick, placement)});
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

    /** Vanilla's draw among a set's structures (ChunkGenerator.createStructures), the biome test standing in for generation. */
    private Holder<Structure> choose(List<StructureSet.StructureSelectionEntry> entries, ChunkPos c, int x, int z,
                                     BiomeSource source, Climate.Sampler climate) {
        int y = heightAt(x, z);
        if (entries.size() == 1) {
            Holder<Structure> only = entries.get(0).structure();
            return fits(only.value(), x, y, z, source, climate) ? only : null;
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
            if (fits(e.structure().value(), x, y, z, source, climate)) {
                return e.structure();
            }
            left.remove(k);
            total -= e.weight();
        }
        return null;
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
