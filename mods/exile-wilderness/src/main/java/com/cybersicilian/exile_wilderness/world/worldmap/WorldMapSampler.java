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
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Samples a level as it generates, on a square grid of {@code step} blocks round (0, 0): the surface biome (asked of
 * the level's own biome source at the land's height, as chunk generation asks it, so ungenerated land reads the same
 * as generated land), the land or sea-floor height (TerrainHeight, the generator's column without its aquifer), the ring and the named region (from Geography, where the level is
 * ring-laid). The Boundary Seas past the land's circle are sampled but belong to no ring or region; a column past the
 * sea's wrapping square or the world border is {@link #VOID}. Off the server thread, on a few
 * low-priority threads of its own; inputs are taken on the server thread by the caller.
 */
public final class WorldMapSampler {
    public static final int VOID = 0xFFFF;

    /** What the sampler reads. geography and rings are null outside a ring-laid level. */
    public record Source(ChunkGenerator generator, RandomState random, LevelHeightAccessor heights, WorldBorder border,
                         boolean ceiling, @Nullable Geography geography) {
    }

    /** Row-major grids of size x size samples; sample (i, j) stands at x = origin + i * step, z = origin + j * step. */
    public record Result(int step, int origin, int size, short[] biome, short[] height, byte[] ring, short[] region,
                         List<Holder<Biome>> biomes, List<Region> regions, long millis) {
    }

    private final Source src;
    private final int step;
    private final int radius;
    private final int size;
    private final TerrainHeight land;
    private final Map<Holder<Biome>, Integer> biomeIndex = new ConcurrentHashMap<>();
    private final List<Holder<Biome>> biomes = Collections.synchronizedList(new ArrayList<>());
    private final Map<Region.Key, Integer> regionIndex = new ConcurrentHashMap<>();
    private final List<Region.Key> keys = Collections.synchronizedList(new ArrayList<>());

    public WorldMapSampler(Source src, int step, int radius) {
        this.src = src;
        this.step = step;
        this.radius = radius - Math.floorMod(radius, step);
        this.size = 2 * this.radius / step + 1;
        this.land = new TerrainHeight(src.generator(), src.random(), src.heights());
    }

    public int size() {
        return size;
    }

    /** Samples every column, then names every region met; progress gets a line now and then. */
    public Result run(int threads, Consumer<String> progress) throws Exception {
        long t0 = System.currentTimeMillis();
        int n = size * size;
        short[] biome = new short[n];
        short[] height = new short[n];
        byte[] ring = new byte[n];
        short[] region = new short[n];
        ExecutorService pool = Executors.newFixedThreadPool(threads, r -> {
            Thread t = new Thread(r, "Exile-WorldMap");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            return t;
        });
        try {
            AtomicInteger rows = new AtomicInteger();
            List<Future<?>> jobs = new ArrayList<>();
            for (int j = 0; j < size; j++) {
                int row = j;
                jobs.add(pool.submit(() -> {
                    sampleRow(row, biome, height, ring, region);
                    int done = rows.incrementAndGet();
                    if (done % Math.max(1, size / 10) == 0) {
                        progress.accept("World map: " + 100 * done / size + "% of the columns sampled");
                    }
                }));
            }
            for (Future<?> f : jobs) {
                f.get();
            }
            List<Region> named = nameRegions(pool, progress);
            return new Result(step, -radius, size, biome, height, ring, region, List.copyOf(biomes), named,
                    System.currentTimeMillis() - t0);
        } finally {
            pool.shutdownNow();
        }
    }

    private void sampleRow(int j, short[] biome, short[] height, byte[] ring, short[] region) {
        BiomeSource source = src.generator().getBiomeSource();
        Climate.Sampler climate = src.random().sampler();
        BoundarySea sea = source instanceof RingBiomeSource r ? r.sea() : BoundarySea.NONE;
        TerrainHeight land = this.land;
        Cells cells = src.geography() == null ? null : src.geography().regions().cells();
        int z = -radius + j * step;
        for (int i = 0; i < size; i++) {
            int x = -radius + i * step;
            int k = j * size + i;
            if (!src.border().isWithinBounds(x + 0.5, z + 0.5)
                    || sea.on() && (Math.abs(x) > sea.half() || Math.abs(z) > sea.half())) {
                biome[k] = (short) VOID;
                region[k] = (short) VOID;
                ring[k] = (byte) 0xFF;
                continue;
            }
            int y = src.ceiling() ? src.generator().getSeaLevel() : land.at(x, z);
            height[k] = (short) y;
            biome[k] = (short) indexOf(source.getNoiseBiome(x >> 2, y >> 2, z >> 2, climate));
            if (cells != null && !sea.sea(x, z)) {
                ring[k] = (byte) cells.ringOf(cells.cellAt(x, z));
                region[k] = (short) indexOf(src.geography().regions().keyAt(x, z));
            } else {
                ring[k] = (byte) 0xFF;
                region[k] = (short) VOID;
            }
        }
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

    private int indexOf(Holder<Biome> b) {
        Integer i = biomeIndex.get(b);
        if (i != null) {
            return i;
        }
        synchronized (biomes) {
            return biomeIndex.computeIfAbsent(b, x -> {
                biomes.add(x);
                return biomes.size() - 1;
            });
        }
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
