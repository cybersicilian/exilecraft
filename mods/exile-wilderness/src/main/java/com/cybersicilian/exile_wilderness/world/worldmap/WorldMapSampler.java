package com.cybersicilian.exile_wilderness.world.worldmap;

import com.cybersicilian.exile_wilderness.geo.Cells;
import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.Region;
import com.cybersicilian.exile_wilderness.world.places.TerrainHeight;
import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import com.cybersicilian.exile_wilderness.world.sea.BoundarySea;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Samples a level as it generates, on a square grid of {@code step} blocks round (0, 0): the surface biome (asked of
 * the level's own biome source at the land's height, as chunk generation asks it, so ungenerated land reads the same
 * as generated land), the land or sea-floor height (TerrainHeight, the generator's column without its aquifer), the
 * ring and the named region (from Geography, where the level is ring-laid). Under a ceiling (the Nether, the
 * Undergarden, the Core) the height is the floor of the highest open space, {@link #SOLID} where the column is rock
 * all the way down, and the biome is read there. The Boundary Seas past the land's circle are sampled but belong to no
 * ring or region; a column past the sea's wrapping square or the world border is {@link #VOID}. Inputs are taken on the
 * server thread by the caller; the work runs on the map's pool.
 */
public final class WorldMapSampler {
    public static final int VOID = 0xFFFF;
    /** The height of a column that is solid from roof to floor. */
    public static final short SOLID = Short.MIN_VALUE;

    /** What the sampler reads. geography is null outside a ring-laid level. */
    public record Source(ChunkGenerator generator, RandomState random, LevelHeightAccessor heights, WorldBorder border,
                         boolean ceiling, @Nullable Geography geography) {
    }

    /** Row-major grids of size x size samples; sample (i, j) stands at x = origin + i * step, z = origin + j * step. */
    public record Result(int step, int origin, int size, short[] biome, short[] height, byte[] ring, short[] region,
                         List<Region> regions, long millis) {
    }

    private final Source src;
    private final int step;
    private final int radius;
    private final int size;
    private final TerrainHeight land;
    private final WorldMapBiomes biomes;
    private final Map<Region.Key, Integer> regionIndex = new ConcurrentHashMap<>();
    private final List<Region.Key> keys = Collections.synchronizedList(new ArrayList<>());

    public WorldMapSampler(Source src, int step, int radius, WorldMapBiomes biomes) {
        this.src = src;
        this.step = step;
        this.radius = radius - Math.floorMod(radius, step);
        this.size = 2 * this.radius / step + 1;
        this.land = new TerrainHeight(src.generator(), src.random(), src.heights());
        this.biomes = biomes;
    }

    public int size() {
        return size;
    }

    /** Samples every column, then names every region met; progress gets a line now and then. */
    public Result run(ExecutorService pool, String what, Consumer<String> progress) throws Exception {
        long t0 = System.currentTimeMillis();
        int n = size * size;
        short[] biome = new short[n];
        short[] height = new short[n];
        byte[] ring = new byte[n];
        short[] region = new short[n];
        WorldMapJobs.rows(pool, size, j -> sampleRow(j, biome, height, ring, region), what, progress);
        List<Region> named = nameRegions(pool, progress);
        return new Result(step, -radius, size, biome, height, ring, region, named, System.currentTimeMillis() - t0);
    }

    private void sampleRow(int j, short[] biome, short[] height, byte[] ring, short[] region) {
        BiomeSource source = src.generator().getBiomeSource();
        Climate.Sampler climate = src.random().sampler();
        BoundarySea sea = source instanceof RingBiomeSource r ? r.sea() : BoundarySea.NONE;
        int seaLevel = src.generator().getSeaLevel();
        Cells cells = src.geography() == null ? null : src.geography().regions().cells();
        int z = -radius + j * step;
        for (int i = 0; i < size; i++) {
            int x = -radius + i * step;
            int k = j * size + i;
            ring[k] = (byte) 0xFF;
            region[k] = (short) VOID;
            if (!onMap(src, sea, x, z)) {
                biome[k] = (short) VOID;
                continue;
            }
            int y;
            if (src.ceiling()) {
                int floor = land.floor(x, z);
                height[k] = floor == TerrainHeight.SOLID ? SOLID : (short) floor;
                y = floor == TerrainHeight.SOLID ? seaLevel : floor;
            } else {
                y = land.at(x, z);
                height[k] = (short) y;
            }
            biome[k] = (short) biomes.indexOf(source.getNoiseBiome(x >> 2, y >> 2, z >> 2, climate));
            if (cells != null && !sea.sea(x, z)) {
                ring[k] = (byte) cells.ringOf(cells.cellAt(x, z));
                region[k] = (short) indexOf(src.geography().regions().keyAt(x, z));
            }
        }
    }

    /**
     * Whether (x, z) is on the map: inside the world border and, with the Boundary Seas, no farther out than the south
     * pole, the rim. Past it the sea wraps over the pole, so the square's corners are places no one reaches.
     */
    static boolean onMap(Source src, BoundarySea sea, int x, int z) {
        return src.border().isWithinBounds(x + 0.5, z + 0.5)
                && !(sea.on() && (double) x * x + (double) z * z > sea.pole() * sea.pole());
    }

    /** Builds every region the grid met (name, kind, peak), in key order. */
    private List<Region> nameRegions(ExecutorService pool, Consumer<String> progress) throws Exception {
        Geography g = src.geography();
        if (g == null) {
            return List.of();
        }
        List<Region.Key> all = List.copyOf(keys);
        progress.accept("World map: naming " + all.size() + " regions");
        List<Future<Region>> jobs = new ArrayList<>();
        for (Region.Key k : all) {
            jobs.add(pool.submit(() -> g.region(k)));
        }
        List<Region> out = new ArrayList<>(all.size());
        for (Future<Region> f : jobs) {
            out.add(f.get());
        }
        return out;
    }

    private int indexOf(Region.Key key) {
        Integer i = regionIndex.get(key);
        if (i != null) {
            return i;
        }
        synchronized (keys) {
            return regionIndex.computeIfAbsent(key, x -> {
                keys.add(x);
                return keys.size() - 1;
            });
        }
    }
}
