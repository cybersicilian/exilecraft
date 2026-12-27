package com.cybersicilian.exile_wilderness.world.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercise the actual block registry and each vanilla heightmap predicate in a bootstrapped world. */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class FathomHeightGameTest {
    private FathomHeightGameTest() {}

    @GameTest(template = "empty")
    public static void everyHeightmapUsesItsPredicateOnTheHighestMatchingBlock(GameTestHelper h) {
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
            h.assertTrue(expected == FathomGenerator.heightOf(column, type, range), type.name());
        }
        h.assertTrue(-4 == FathomGenerator.heightOf(column, Heightmap.Types.OCEAN_FLOOR_WG, range), "OCEAN_FLOOR_WG");
        h.assertTrue(-1 == FathomGenerator.heightOf(column, Heightmap.Types.WORLD_SURFACE_WG, range), "WORLD_SURFACE_WG");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void emptyAndOutOfRangeColumnsReturnTheMinimum(GameTestHelper h) {
        LevelHeightAccessor range = LevelHeightAccessor.create(-8, 8);
        NoiseColumn empty = new NoiseColumn(-8, new BlockState[] {
                Blocks.AIR.defaultBlockState(), Blocks.AIR.defaultBlockState(), Blocks.AIR.defaultBlockState(),
                Blocks.AIR.defaultBlockState(), Blocks.AIR.defaultBlockState(), Blocks.AIR.defaultBlockState(),
                Blocks.AIR.defaultBlockState(), Blocks.AIR.defaultBlockState()});
        for (Heightmap.Types type : Heightmap.Types.values()) {
            h.assertTrue(-8 == FathomGenerator.heightOf(empty, type, range), "empty column " + type);
            h.assertTrue(-8 == FathomGenerator.heightOf(null, type, range), "null column " + type);
        }
        h.succeed();
    }
}
