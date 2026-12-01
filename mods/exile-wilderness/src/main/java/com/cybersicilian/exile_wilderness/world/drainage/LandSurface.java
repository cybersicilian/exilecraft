package com.cybersicilian.exile_wilderness.world.drainage;

import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * The land as the drainage plan reads it, from the terrain noise alone (so from the seed, before anything generates,
 * from any thread): the surface where the noise's smooth initial density first turns solid from the top, as vanilla's
 * aquifers read it (NoiseChunk's preliminary surface level, here found to the block by a coarse scan and a bisection),
 * and the rain a column gets from the climate's humidity. A generator that isn't noise-based falls back to its base
 * height, which is dearer.
 */
final class LandSurface {
    /** Where vanilla's preliminary surface level counts the initial density as solid. */
    private static final double SOLID = 0.390625;
    private static final int STEP = 16;

    private final ChunkGenerator generator;
    private final RandomState random;
    private final LevelHeightAccessor heights;
    private final DensityFunction initial;
    private final DensityFunction humidity;
    private final int minY;
    private final int maxY;
    private final int seaLevel;

    private LandSurface(ChunkGenerator generator, RandomState random, LevelHeightAccessor heights) {
        this.generator = generator;
        this.random = random;
        this.heights = heights;
        boolean noise = generator instanceof NoiseBasedChunkGenerator;
        this.initial = noise ? random.router().initialDensityWithoutJaggedness() : null;
        this.humidity = random.router().vegetation();
        this.minY = generator.getMinY();
        this.maxY = generator.getMinY() + generator.getGenDepth() - 1;
        this.seaLevel = generator.getSeaLevel();
    }

    static LandSurface of(ChunkGenerator generator, RandomState random, LevelHeightAccessor heights) {
        return new LandSurface(generator, random, heights);
    }

    /** The top solid block of the column, as the smooth terrain has it. */
    int surface(int x, int z) {
        if (initial == null) {
            return generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, random) - 1;
        }
        int y = maxY;
        while (y >= minY && !solid(x, y, z)) {
            y -= STEP;
        }
        if (y < minY) {
            return minY;
        }
        int lo = y;
        int hi = Math.min(y + STEP, maxY + 1); // solid at lo, open at hi (or the top of the world)
        while (hi - lo > 1) {
            int mid = (lo + hi) >>> 1;
            if (solid(x, mid, z)) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    /** The column's base height the dear way, for comparing against the smooth reading. */
    int baseHeight(int x, int z) {
        return generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, random) - 1;
    }

    /** The column's share of full rain, 0 (driest) to 1 (wettest), from the climate's humidity. */
    float rain(int x, int z) {
        double h = humidity.compute(new DensityFunction.SinglePointContext(x, seaLevel, z));
        return (float) Math.max(0, Math.min(1, (h + 1) / 2));
    }

    private boolean solid(int x, int y, int z) {
        return initial.compute(new DensityFunction.SinglePointContext(x, y, z)) > SOLID;
    }
}
