package com.cybersicilian.exile_wilderness.world.places;

import javax.annotation.Nullable;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;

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
        NoiseGeneratorSettings s = NoiseColumn.settings(generator);
        if (s != null) {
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

    /** Answer of {@link #floor} for a column solid from roof to bottom. */
    public static final int SOLID = Integer.MIN_VALUE;

    /** The y just above the top solid block of the column at (x, z), or the world's floor if none. */
    public int at(int x, int z) {
        if (bare == null) {
            return generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
        }
        return scan(x, z, false);
    }

    /**
     * Under a ceiling (the Nether, the Undergarden): going down through the roof to the first open block, then on to
     * the first solid one, the floor of the highest open space; the y just above it. {@link #SOLID} for a column solid
     * all the way down, the world's floor when the open space reaches it.
     */
    public int floor(int x, int z) {
        if (bare == null) {
            return generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
        }
        return scan(x, z, true);
    }

    private int scan(int x, int z, boolean belowRoof) {
        boolean open = !belowRoof;
        try (NoiseColumn column = new NoiseColumn(random, bare, fluids, heights, x, z)) {
            for (int y = column.maxY(); y >= column.minY(); y--) {
                boolean solid = Heightmap.Types.OCEAN_FLOOR_WG.isOpaque().test(column.at(y));
                if (solid && open) {
                    return y + 1;
                }
                open |= !solid;
            }
        }
        return open ? heights.getMinBuildHeight() : SOLID;
    }
}
