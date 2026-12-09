package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_wilderness.geo.Terrain;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Geography's view of a level: the ground from the biome the generator picks at the surface (through the ring
 * layer, so it is the biome you see), the height from the terrain noise (TerrainHeight). Both are pure functions of the seed and work
 * on chunks that haven't generated, from any thread, as structure placement does.
 */
public final class LevelTerrain implements Terrain {
    private static final TagKey<Biome> SWAMP = c("is_swamp");
    private static final TagKey<Biome> DESERT = c("is_desert");
    private static final TagKey<Biome> BADLANDS = c("is_badlands");
    private static final TagKey<Biome> SNOWY = c("is_snowy");
    private static final TagKey<Biome> ICY = c("is_icy");
    private static final TagKey<Biome> MOUNTAIN = c("is_mountain");
    private static final TagKey<Biome> FOREST = c("is_forest");

    private static final Ground[] GROUND = Ground.values();
    /**
     * Tiles of ground held at most: 4096 × 4 KiB = 16 MiB, most of the map at once. A biome read costs a full climate
     * sample (on the sphere, through the ring, Lithostitched, Blueprint and Biolith layers), and the region survey and
     * place index read the same quarts many times over (river scans step 2 blocks on a 4-block grid; neighbouring border
     * scans overlap): uncached it held a new world's history for over eight minutes (2026-12-04).
     */
    private static final int TILES = 4096;

    private final ChunkGenerator generator;
    private final RandomState random;
    private final TerrainHeight heights;
    private final Map<Holder<Biome>, Ground> grounds = new ConcurrentHashMap<>();
    private final QuartCache quarts = new QuartCache(TILES, this::read);

    LevelTerrain(ChunkGenerator generator, RandomState random, LevelHeightAccessor heights) {
        this.generator = generator;
        this.random = random;
        this.heights = new TerrainHeight(generator, random, heights);
    }

    @Override
    public Ground ground(int x, int z) {
        return GROUND[quarts.at(x >> 2, z >> 2)];
    }

    /** The ground of the biome at a quart, uncached: a full climate read through every biome-source layer. */
    private int read(int qx, int qz) {
        Holder<Biome> b = generator.getBiomeSource().getNoiseBiome(qx, seaLevel() >> 2, qz, random.sampler());
        return grounds.computeIfAbsent(b, LevelTerrain::classify).ordinal();
    }

    @Override
    public int height(int x, int z) {
        return heights.at(x, z);
    }

    @Override
    public int seaLevel() {
        return generator.getSeaLevel();
    }

    /** A biome's broad kind of ground (also the world map's colouring). */
    public static Ground classify(Holder<Biome> b) {
        if (b.is(BiomeTags.IS_OCEAN) || b.is(BiomeTags.IS_DEEP_OCEAN)) {
            return Ground.OCEAN;
        }
        if (b.is(BiomeTags.IS_RIVER)) {
            return Ground.RIVER;
        }
        if (b.is(BiomeTags.IS_BEACH)) {
            return Ground.SHORE;
        }
        if (b.is(SWAMP)) {
            return Ground.MARSH;
        }
        if (b.is(BiomeTags.IS_MOUNTAIN) || b.is(MOUNTAIN)) {
            return Ground.PEAK;
        }
        if (b.is(SNOWY) || b.is(ICY)) {
            return Ground.SNOW;
        }
        if (b.is(DESERT) || b.is(BADLANDS) || b.is(BiomeTags.IS_BADLANDS)) {
            return Ground.DRY;
        }
        if (b.is(BiomeTags.IS_FOREST) || b.is(FOREST) || b.is(BiomeTags.IS_JUNGLE) || b.is(BiomeTags.IS_TAIGA)) {
            return Ground.WOOD;
        }
        return Ground.OPEN;
    }

    private static TagKey<Biome> c(String path) {
        return TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", path));
    }
}
