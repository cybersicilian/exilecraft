package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.geo.drainage.Ground;
import com.cybersicilian.exile_wilderness.world.noise.ColumnReads;
import java.util.function.UnaryOperator;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * The land as the drainage plan reads it, from the terrain noise alone (so from the seed, before anything generates,
 * from any thread), and the rain a column gets from the climate's humidity. The surface is the top block where the
 * final density turns solid, as the terrain has it: a coarse scan of the smooth initial density (vanilla's preliminary
 * surface, which is cheap but strays 16 blocks on average from the real ground in this pack's terrain) says where to
 * look, then the final density is scanned down from well above that and bisected to the block. A generator that isn't
 * noise-based falls back to its base height, which is dearer.
 */
final class LandSurface {
    /** Where vanilla's preliminary surface level counts the initial density as solid. */
    private static final double SOLID = 0.390625;
    /** The smooth scan's step; its answer only says where to start the fine one. */
    private static final int COARSE = 32;
    /** How far above the smooth guess the fine scan starts, and how far it climbs again when that is still solid. */
    private static final int REACH = 80;
    /** The fine scan's step before bisecting; thinner than any terrain feature that matters to a stream. */
    private static final int FINE = 8;
    /** The near search's step from its guess before bisecting. */
    private static final int NEAR = 4;
    /** How far the near search walks from its guess before reading the column the long way. */
    private static final int FAR = 48;

    private final ChunkGenerator generator;
    private final RandomState random;
    private final LevelHeightAccessor heights;
    private final DensityFunction initial;
    private final DensityFunction terrain;
    private final DensityFunction humidity;
    private final int minY;
    private final int maxY;
    private final int seaLevel;

    private LandSurface(ChunkGenerator generator, RandomState random, LevelHeightAccessor heights,
                        DensityFunction initial, DensityFunction terrain, DensityFunction humidity) {
        this.generator = generator;
        this.random = random;
        this.heights = heights;
        this.initial = initial;
        this.terrain = terrain;
        this.humidity = humidity;
        this.minY = generator.getMinY();
        this.maxY = generator.getMinY() + generator.getGenDepth() - 1;
        this.seaLevel = generator.getSeaLevel();
    }

    static LandSurface of(ChunkGenerator generator, RandomState random, LevelHeightAccessor heights) {
        boolean noise = generator instanceof NoiseBasedChunkGenerator;
        return new LandSurface(generator, random, heights,
                noise ? random.router().initialDensityWithoutJaggedness() : null,
                noise ? random.router().finalDensity() : null, random.router().vegetation());
    }

    /**
     * The reading for one thread, with each column's 2D noise worked out once instead of at every height tried, and
     * flat-cached functions taken at y = 0 as chunk fill takes them ({@link ColumnReads}): a fraction of the noise, and
     * the terrain's own value where the plain read takes a flat-cached function at the height it happens to try.
     */
    LandSurface forThread() {
        UnaryOperator<DensityFunction> cached = ColumnReads.shared();
        return new LandSurface(generator, random, heights, initial == null ? null : cached.apply(initial),
                terrain == null ? null : cached.apply(terrain), cached.apply(humidity));
    }

    /** The top solid block of the column, as the terrain has it. */
    int surface(int x, int z) {
        if (initial == null) {
            return baseHeight(x, z);
        }
        int y = maxY;
        while (y > minY && !smoothSolid(x, y, z)) {
            y -= COARSE;
        }
        int hi = Math.min(maxY, Math.max(minY, y) + COARSE + REACH);
        while (hi < maxY && solid(x, hi, z)) {
            hi = Math.min(maxY, hi + REACH);
        }
        int lo = hi;
        while (lo > minY && !solid(x, lo, z)) {
            hi = lo;
            lo -= FINE;
        }
        if (lo <= minY) {
            return minY;
        }
        while (hi - lo > 1) { // solid at lo, open at hi
            int mid = (lo + hi) >>> 1;
            if (solid(x, mid, z)) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    /**
     * The top solid block of the column, searched from a nearby column's answer: steps from the guess to where the
     * ground turns open and bisects, so smooth land costs a handful of readings rather than {@link #surface}'s thirty.
     * A ledge over the answer, a long walk or no guess reads the column the long way.
     */
    int surfaceNear(int x, int z, int guess) {
        if (initial == null || guess == Ground.NO_GUESS || guess <= minY || guess >= maxY) {
            return surface(x, z);
        }
        int lo;
        int hi;
        if (solid(x, guess, z)) {
            lo = guess;
            hi = guess + NEAR;
            while (hi >= maxY || solid(x, hi, z)) {
                if (hi >= maxY || hi - guess > FAR) {
                    return surface(x, z);
                }
                lo = hi;
                hi += NEAR;
            }
        } else {
            hi = guess;
            lo = guess - NEAR;
            while (lo <= minY || !solid(x, lo, z)) {
                if (lo <= minY || guess - lo > FAR) {
                    return surface(x, z);
                }
                hi = lo;
                lo -= NEAR;
            }
        }
        while (hi - lo > 1) { // solid at lo, open at hi
            int mid = (lo + hi) >>> 1;
            if (solid(x, mid, z)) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        for (int up = FINE; up <= 3 * FINE && hi + up < maxY; up += FINE) {
            if (solid(x, hi + up, z)) {
                return surface(x, z); // under a ledge: the long way finds the top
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

    private boolean smoothSolid(int x, int y, int z) {
        return initial.compute(new DensityFunction.SinglePointContext(x, y, z)) > SOLID;
    }

    private boolean solid(int x, int y, int z) {
        return terrain.compute(new DensityFunction.SinglePointContext(x, y, z)) > 0;
    }
}
