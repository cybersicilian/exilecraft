package com.cybersicilian.exile_wilderness.world.worldmap;

import com.cybersicilian.exile_wilderness.world.places.NoiseColumn;
import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import com.cybersicilian.exile_wilderness.world.sea.BoundarySea;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.common.Tags;

/**
 * The overworld's underground at true scale, for the map's slices and the globe's cut faces: on a grid of {@code step}
 * blocks, each column read in {@code cellHeight}-block cells from the world's floor to its roof, each cell's block at
 * its middle (the noise with its aquifer and ore veins, so caves hold their water and lava), sorted into {@link #KINDS};
 * and the cave biome at the middle of each {@code bandHeight}-block band. Columns past the land (the border, the sea's
 * square) are air with no biome. Structures and carvers aren't in it: it is the ground as the noise lays it.
 */
public final class WorldMapVolume {
    public static final List<String> KINDS = List.of("air", "stone", "water", "lava", "ore");
    private static final byte AIR = 0;
    private static final byte STONE = 1;
    private static final byte WATER = 2;
    private static final byte LAVA = 3;
    private static final byte ORE = 4;

    /** cell[(j * size + i) * cells + c] is an index into KINDS; biome[(j * size + i) * bands + b] a biome index. */
    public record Result(int step, int origin, int size, int minY, int cellHeight, int cells, byte[] cell,
                         int bandHeight, int bands, short[] biome) {
    }

    private final WorldMapSampler.Source src;
    private final int step;
    private final int radius;
    private final int size;
    private final int cellHeight;
    private final int bandHeight;
    private final WorldMapBiomes biomes;

    public WorldMapVolume(WorldMapSampler.Source src, int step, int radius, int cellHeight, int bandHeight,
                          WorldMapBiomes biomes) {
        this.src = src;
        this.step = step;
        this.radius = radius - Math.floorMod(radius, step);
        this.size = 2 * this.radius / step + 1;
        this.cellHeight = cellHeight;
        this.bandHeight = bandHeight;
        this.biomes = biomes;
    }

    public int size() {
        return size;
    }

    /** Null for a generator that isn't noise-based (nothing to read the underground from). */
    public Result run(ExecutorService pool, Consumer<String> progress) throws Exception {
        NoiseGeneratorSettings settings = NoiseColumn.settings(src.generator());
        if (settings == null) {
            return null;
        }
        Aquifer.FluidPicker fluids = NoiseColumn.fluids(settings);
        int minY = src.heights().getMinBuildHeight();
        int cells = src.heights().getHeight() / cellHeight;
        int bands = src.heights().getHeight() / bandHeight;
        byte[] cell = new byte[size * size * cells];
        short[] biome = new short[size * size * bands];
        BiomeSource source = src.generator().getBiomeSource();
        BoundarySea sea = source instanceof RingBiomeSource r ? r.sea() : BoundarySea.NONE;
        WorldMapJobs.rows(pool, size, j -> {
            Climate.Sampler climate = src.random().sampler();
            int z = -radius + j * step;
            for (int i = 0; i < size; i++) {
                int x = -radius + i * step;
                int k = j * size + i;
                if (!WorldMapSampler.onMap(src, sea, x, z)) {
                    Arrays.fill(biome, k * bands, (k + 1) * bands, (short) WorldMapSampler.VOID);
                    continue; // cells stay air
                }
                try (NoiseColumn column = new NoiseColumn(src.random(), settings, fluids, src.heights(), x, z)) {
                    for (int c = cells - 1; c >= 0; c--) {
                        cell[k * cells + c] = kind(column.at(minY + c * cellHeight + cellHeight / 2));
                    }
                }
                for (int b = 0; b < bands; b++) {
                    int y = minY + b * bandHeight + bandHeight / 2;
                    biome[k * bands + b] = (short) biomes.indexOf(source.getNoiseBiome(x >> 2, y >> 2, z >> 2, climate));
                }
            }
        }, "underground", progress);
        return new Result(step, -radius, size, minY, cellHeight, cells, cell, bandHeight, bands, biome);
    }

    private static byte kind(BlockState state) {
        if (state.isAir()) {
            return AIR;
        }
        FluidState fluid = state.getFluidState();
        if (!fluid.isEmpty()) {
            return fluid.is(FluidTags.LAVA) ? LAVA : WATER;
        }
        if (state.is(Tags.Blocks.ORES) || state.is(Tags.Blocks.STORAGE_BLOCKS_RAW_COPPER)
                || state.is(Tags.Blocks.STORAGE_BLOCKS_RAW_IRON)) {
            return ORE;
        }
        return STONE;
    }
}
