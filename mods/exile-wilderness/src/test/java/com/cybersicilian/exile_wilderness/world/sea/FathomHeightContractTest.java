package com.cybersicilian.exile_wilderness.world.sea;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.junit.jupiter.api.Test;

class FathomHeightContractTest {
    @Test
    void everyHeightmapUsesItsPredicateOnTheHighestMatchingBlock() {
        LevelHeightAccessor range = LevelHeightAccessor.create(-8, 8);
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState rock = Blocks.DEEPSLATE.defaultBlockState();
        // A submerged overhang, a hollow below it, and water above it.
        NoiseColumn column = new NoiseColumn(-8, new BlockState[] {rock, rock, air, rock, air, water, water, air});
        for (Heightmap.Types type : Heightmap.Types.values()) {
            int expected = -8;
            for (int y = -1; y >= -8; y--) {
                if (type.isOpaque().test(column.getBlock(y))) { expected = y + 1; break; }
            }
            assertEquals(expected, FathomGenerator.heightOf(column, type, range), type.name());
        }
        assertEquals(-4, FathomGenerator.heightOf(column, Heightmap.Types.OCEAN_FLOOR_WG, range));
        assertEquals(-1, FathomGenerator.heightOf(column, Heightmap.Types.WORLD_SURFACE_WG, range));
    }

    @Test
    void emptyAndOutOfRangeColumnsReturnTheMinimum() {
        LevelHeightAccessor range = LevelHeightAccessor.create(-8, 8);
        NoiseColumn empty = new NoiseColumn(-8, new BlockState[] {
                Blocks.AIR.defaultBlockState(), Blocks.AIR.defaultBlockState(), Blocks.AIR.defaultBlockState(),
                Blocks.AIR.defaultBlockState(), Blocks.AIR.defaultBlockState(), Blocks.AIR.defaultBlockState(),
                Blocks.AIR.defaultBlockState(), Blocks.AIR.defaultBlockState()});
        for (Heightmap.Types type : Heightmap.Types.values()) {
            assertEquals(-8, FathomGenerator.heightOf(empty, type, range));
            assertEquals(-8, FathomGenerator.heightOf(null, type, range));
        }
    }
}
