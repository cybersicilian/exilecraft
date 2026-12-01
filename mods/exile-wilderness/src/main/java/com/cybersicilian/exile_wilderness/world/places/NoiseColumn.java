package com.cybersicilian.exile_wilderness.world.places;

import java.util.Arrays;
import javax.annotation.Nullable;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * One block column of a noise generator's terrain, read as chunk generation reads it but without building a chunk:
 * the interpolated noise, the aquifer and ore veins as the settings say, and no structure reshaping the ground (as in
 * the generator's own column scan). For probes that ask a few columns (TerrainHeight, the world map's underground).
 * Reading top-down is cheapest. Pure in the seed, from any thread; one column per thread, closed after use.
 */
public final class NoiseColumn implements AutoCloseable {
    private final Column column;
    private final BlockState defaultBlock;
    private final int x;
    private final int z;
    private final double fx;
    private final double fz;
    private final int cellHeight;
    private final int cellMinY;
    private final int cellsY;
    private int selected = -1;

    public NoiseColumn(RandomState random, NoiseGeneratorSettings settings, Aquifer.FluidPicker fluids,
                       LevelHeightAccessor heights, int x, int z) {
        NoiseSettings ns = settings.noiseSettings().clampToHeightAccessor(heights);
        int cellWidth = ns.getCellWidth();
        this.cellHeight = ns.getCellHeight();
        this.cellMinY = Mth.floorDiv(ns.minY(), cellHeight);
        this.cellsY = Math.max(0, Mth.floorDiv(ns.height(), cellHeight));
        this.x = x;
        this.z = z;
        this.fx = (double) Math.floorMod(x, cellWidth) / cellWidth;
        this.fz = (double) Math.floorMod(z, cellWidth) / cellWidth;
        this.defaultBlock = settings.defaultBlock();
        this.column = new Column(random, Math.floorDiv(x, cellWidth) * cellWidth, Math.floorDiv(z, cellWidth) * cellWidth,
                ns, settings, fluids);
        column.initializeForFirstCellX();
        column.advanceCellX(0);
    }

    /** The noise settings of a noise-based generator, or null for any other. */
    public static @Nullable NoiseGeneratorSettings settings(ChunkGenerator generator) {
        return generator instanceof NoiseBasedChunkGenerator noise ? noise.generatorSettings().value() : null;
    }

    /** Vanilla's fluids (NoiseBasedChunkGenerator's own picker): lava below -54 (or the sea), else the sea's fluid. */
    public static Aquifer.FluidPicker fluids(NoiseGeneratorSettings settings) {
        Aquifer.FluidStatus lava = new Aquifer.FluidStatus(-54, Blocks.LAVA.defaultBlockState());
        Aquifer.FluidStatus sea = new Aquifer.FluidStatus(settings.seaLevel(), settings.defaultFluid());
        int below = Math.min(-54, settings.seaLevel());
        return (bx, by, bz) -> by < below ? lava : sea;
    }

    /** The lowest y the noise fills. */
    public int minY() {
        return cellMinY * cellHeight;
    }

    /** The highest y the noise fills. */
    public int maxY() {
        return (cellMinY + cellsY) * cellHeight - 1;
    }

    /** The block the noise puts at y (the default block where it says solid); air outside minY..maxY. */
    public BlockState at(int y) {
        int cy = Math.floorDiv(y, cellHeight) - cellMinY;
        if (cy < 0 || cy >= cellsY) {
            return Blocks.AIR.defaultBlockState();
        }
        if (cy != selected) {
            column.selectCellYZ(cy, 0);
            selected = cy;
        }
        column.updateForY(y, (double) Math.floorMod(y, cellHeight) / cellHeight);
        column.updateForX(x, fx);
        column.updateForZ(z, fz);
        BlockState state = column.state();
        return state == null ? defaultBlock : state;
    }

    @Override
    public void close() {
        column.stopInterpolation();
    }

    /** No structure reshapes the terrain, as in the generator's own column scan (its marker isn't visible here). */
    private static final DensityFunctions.BeardifierOrMarker NO_STRUCTURES = new DensityFunctions.BeardifierOrMarker() {
        @Override
        public double compute(DensityFunction.FunctionContext context) {
            return 0;
        }

        @Override
        public void fillArray(double[] values, DensityFunction.ContextProvider provider) {
            Arrays.fill(values, 0);
        }

        @Override
        public double minValue() {
            return 0;
        }

        @Override
        public double maxValue() {
            return 0;
        }
    };

    /** One cell-wide noise column, as the generator's own column scan builds it; null state means solid. */
    private static final class Column extends NoiseChunk {
        Column(RandomState random, int x, int z, NoiseSettings ns, NoiseGeneratorSettings settings,
               Aquifer.FluidPicker fluids) {
            super(1, random, x, z, ns, NO_STRUCTURES, settings, fluids, Blender.empty());
        }

        @Nullable
        BlockState state() {
            return getInterpolatedState();
        }
    }
}
