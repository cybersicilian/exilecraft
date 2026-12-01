package com.cybersicilian.exile_wilderness.world.places;

import java.util.Arrays;
import javax.annotation.Nullable;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * The land's height at a column, where solid ground starts: what {@code getBaseHeight(OCEAN_FLOOR_WG)} answers, for
 * about half the work. It reads the same interpolated noise column, but with the aquifer and ore veins left out. A
 * height probe only asks where solid ground starts, and an aquifer only decides what fills the empty blocks (water,
 * lava or air), yet it costs about half of every probe (profiled on the world map, 2026-12-01). The one solid an aquifer
 * adds, the thin barrier between two aquifers, is ignored. A generator that isn't noise-based gets its own answer.
 * Pure in the seed, from any thread.
 */
public final class TerrainHeight {
    private final ChunkGenerator generator;
    private final RandomState random;
    private final LevelHeightAccessor heights;
    @Nullable
    private final NoiseGeneratorSettings bare;
    private final Aquifer.FluidPicker fluids;

    public TerrainHeight(ChunkGenerator generator, RandomState random, LevelHeightAccessor heights) {
        this.generator = generator;
        this.random = random;
        this.heights = heights;
        if (generator instanceof NoiseBasedChunkGenerator noise) {
            NoiseGeneratorSettings s = noise.generatorSettings().value();
            this.bare = new NoiseGeneratorSettings(s.noiseSettings(), s.defaultBlock(), s.defaultFluid(), s.noiseRouter(),
                    s.surfaceRule(), s.spawnTarget(), s.seaLevel(), s.disableMobGeneration(), false, false,
                    s.useLegacyRandomSource());
            Aquifer.FluidStatus sea = new Aquifer.FluidStatus(s.seaLevel(), s.defaultFluid());
            this.fluids = (x, y, z) -> sea; // only fills empty blocks, which a height probe never stops on
        } else {
            this.bare = null;
            this.fluids = (x, y, z) -> null;
        }
    }

    /** The y just above the top solid block of the column at (x, z), or the world's floor if none. */
    public int at(int x, int z) {
        if (bare == null) {
            return generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
        }
        NoiseSettings ns = bare.noiseSettings().clampToHeightAccessor(heights);
        int cellHeight = ns.getCellHeight();
        int cellWidth = ns.getCellWidth();
        int cellMinY = Mth.floorDiv(ns.minY(), cellHeight);
        int cellsY = Mth.floorDiv(ns.height(), cellHeight);
        if (cellsY <= 0) {
            return heights.getMinBuildHeight();
        }
        double fx = (double) Math.floorMod(x, cellWidth) / cellWidth;
        double fz = (double) Math.floorMod(z, cellWidth) / cellWidth;
        Column column = new Column(random, Math.floorDiv(x, cellWidth) * cellWidth,
                Math.floorDiv(z, cellWidth) * cellWidth, ns, bare, fluids);
        column.initializeForFirstCellX();
        column.advanceCellX(0);
        try {
            for (int cy = cellsY - 1; cy >= 0; cy--) {
                column.selectCellYZ(cy, 0);
                for (int dy = cellHeight - 1; dy >= 0; dy--) {
                    int y = (cellMinY + cy) * cellHeight + dy;
                    column.updateForY(y, (double) dy / cellHeight);
                    column.updateForX(x, fx);
                    column.updateForZ(z, fz);
                    BlockState state = column.state();
                    if (Heightmap.Types.OCEAN_FLOOR_WG.isOpaque().test(state == null ? bare.defaultBlock() : state)) {
                        return y + 1;
                    }
                }
            }
            return heights.getMinBuildHeight();
        } finally {
            column.stopInterpolation();
        }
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
