package com.cybersicilian.exile_wilderness.world.noise;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ColumnPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseSettings;

/**
 * Sky culling (docs/performance.md § Sky culling): the noise fill stops at a height over which a chunk can only be
 * air, instead of reading every noise up to the top of the world to find that out block by block. The height comes
 * from limits on the terrain's density ({@link DensityBounds}), so the finished blocks are the ones the whole fill
 * would give. Three things read less for it:
 * <ul>
 * <li>the noise fill: no noise cells over the cut;
 * <li>the aquifer: no search for the nearest bodies of water over the {@link #skyline};
 * <li>the preliminary surface: its scan starts just over the land, not at the top of the world.
 * </ul>
 * A single column's base height is left whole: cut, it timed no faster. One per noise chunk, used by the one thread
 * that holds it. On for the Wayworks Overworld;
 * {@code -Dexile.skyCull=false} turns it off.
 */
public final class SkyCull {
    public static final boolean ON = !"false".equals(System.getProperty("exile.skyCull"));

    /** The density the preliminary surface scan stops at (NoiseChunk.computePreliminarySurfaceLevel). */
    private static final double SURFACE = 0.390625;
    /** Structures shape land at most 12 blocks past their pieces in vanilla; mods' own kernels reach further. */
    private static final int SHAPED = 32;
    /**
     * An aquifer's centre lies at most 22 blocks under a block that asks for it (the grid's 12 a step, one step down),
     * and answers with the sea's own level when it is more than 12 + 8 over the preliminary surface.
     */
    private static final int AQUIFER_BELOW = 22;
    private static final int AQUIFER_CLEAR = 20;

    /** What the mixin on NoiseChunk offers. */
    public interface Holder {
        /** The chunk's sky cull, made when first asked for. */
        SkyCull exile$sky();

        /** Over this height every aquifer answers air where there is no land. */
        int exile$skyline();

        /** Lets go of the noise slices over the lowest {@code cells} cells, before the first is filled. */
        void exile$trim(int cells);
    }

    private final NoiseSettings settings;
    private final DensityFunction density;
    private final DensityFunction surface;
    private final int quartX;
    private final int quartZ;
    private final int quarts;
    private final DensityBounds in = new DensityBounds(true);
    private final DensityBounds out = new DensityBounds(false);
    private DensityBounds.Node surfaceIn;
    private DensityBounds.Node surfaceOut;
    private final Long2IntOpenHashMap ceilings = new Long2IntOpenHashMap();
    private int skyline = Integer.MAX_VALUE;

    /**
     * @param density the chunk's whole density, as its blocks read it (structures' shaping included)
     * @param surface the chunk's initial density without jaggedness
     * @param x       the chunk's first block, and {@code width} the blocks its noise cells cover each way
     */
    public SkyCull(NoiseSettings settings, DensityFunction density, DensityFunction surface, int x, int z, int width) {
        this.settings = settings;
        this.density = density;
        this.surface = surface;
        quartX = QuartPos.fromBlock(x);
        quartZ = QuartPos.fromBlock(z);
        quarts = QuartPos.fromBlock(width);
        ceilings.defaultReturnValue(Integer.MIN_VALUE);
    }

    /** The height over which no structure near this chunk shapes its land. */
    public static int built(StructureManager structures, ChunkPos chunk) {
        int top = Integer.MIN_VALUE;
        for (var start : structures.startsForStructure(chunk, s -> true)) {
            if (start.isValid()) {
                top = Math.max(top, start.getBoundingBox().maxY() + SHAPED);
            }
        }
        return top;
    }

    public int skyline() {
        return skyline;
    }

    /**
     * How many noise cells, from the bottom, can hold anything but air in these columns; also finds the skyline.
     *
     * @param built the height over which no structure shapes the land
     * @param sea   the sea's level
     */
    public int cells(int x0, int x1, int z0, int z1, int built, int sea) {
        int cell = settings.getCellHeight();
        int bottom = Math.floorDiv(settings.minY(), cell) * cell;
        int count = Math.floorDiv(settings.height(), cell);
        skyline = findSkyline(x0, x1, z0, z1, sea);
        int clear = Math.max(skyline, built) + 1;
        if (clear >= bottom + count * cell) {
            return count;
        }
        in.built(built);
        int width = settings.getCellWidth();
        DensityBounds.Node all = in.blocks(density, corners(quartX, width), corners(quartZ, width));
        int low = Math.max(0, Math.ceilDiv(clear - bottom, cell));
        int high = count;
        while (low < high) {
            int mid = (low + high) >>> 1;
            in.heights(bottom + mid * cell, bottom + count * cell);
            if (in.upper(all) <= -DensityBounds.SLACK) {
                high = mid;
            } else {
                low = mid + 1;
            }
        }
        return high;
    }

    private int[] corners(int quart, int width) {
        int[] at = new int[QuartPos.toBlock(quarts) / width + 1];
        for (int i = 0; i < at.length; i++) {
            at[i] = QuartPos.toBlock(quart) + i * width;
        }
        return at;
    }

    /** Every aquifer centre these columns may ask for lies in a 10x10 corner of a chunk: three quarts each way. */
    private int findSkyline(int x0, int x1, int z0, int z1, int sea) {
        int land = sea;
        for (int gx = Math.floorDiv(x0 - 5, 16); gx <= Math.floorDiv(x1 - 5, 16) + 1; gx++) {
            for (int gz = Math.floorDiv(z0 - 5, 16); gz <= Math.floorDiv(z1 - 5, 16) + 1; gz++) {
                for (int q = 0; q < 9; q++) {
                    land = Math.max(land, ceiling(gx * 16 + q / 3 * 4, gz * 16 + q % 3 * 4) + AQUIFER_CLEAR);
                }
            }
        }
        return land + AQUIFER_BELOW;
    }

    /** The highest step of the preliminary surface scan that may stop it, at a quart's corner; under the world if none. */
    public int ceiling(int x, int z) {
        long key = ColumnPos.asLong(x, z);
        int known = ceilings.get(key);
        if (known != Integer.MIN_VALUE) {
            return known;
        }
        int dx = QuartPos.fromBlock(x) - quartX;
        int dz = QuartPos.fromBlock(z) - quartZ;
        boolean inside = dx >= 0 && dz >= 0 && dx <= quarts && dz <= quarts;
        DensityBounds bounds = inside ? in : out;
        DensityBounds.Node land;
        if (inside) {
            land = surfaceIn == null ? surfaceIn = in.column(surface) : surfaceIn;
        } else {
            land = surfaceOut == null ? surfaceOut = out.column(surface) : surfaceOut;
        }
        int cell = settings.getCellHeight();
        int top = settings.minY() + settings.height();
        bounds.at(x, z);
        int low = 0;
        int high = settings.height() / cell + 1;
        // The scan's steps, counted up from the bottom: the lowest from which every step up is clear
        int bottom = top - (high - 1) * cell;
        while (low < high) {
            int mid = (low + high) >>> 1;
            bounds.heights(bottom + mid * cell, top);
            if (bounds.upper(land) <= SURFACE - DensityBounds.SLACK) {
                high = mid;
            } else {
                low = mid + 1;
            }
        }
        int ceiling = bottom + (high - 1) * cell;
        ceilings.put(key, ceiling);
        return ceiling;
    }

    /** The height range the preliminary surface scan need cover at this column, for its own {@code height}. */
    public int scanned(int x, int z) {
        return Math.min(settings.height(), ceiling(x, z) - settings.minY());
    }
}
