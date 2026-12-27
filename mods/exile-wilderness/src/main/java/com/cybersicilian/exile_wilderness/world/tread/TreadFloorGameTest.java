package com.cybersicilian.exile_wilderness.world.tread;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class TreadFloorGameTest {
    private TreadFloorGameTest() {}

    @GameTest(template = "empty")
    public static void readsRealFloorAndObstacles(GameTestHelper h) {
        BlockPos base = h.absolutePos(new BlockPos(2, 2, 2));
        var level = h.getLevel();
        level.setBlockAndUpdate(base.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(base, Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(base.above(), Blocks.WATER.defaultBlockState());
        var floor = new TreadFloor(level, base.getX() - 1, base.getX() + 1, base.getZ() - 1, base.getZ() + 1);
        var p = new FloorRoute.Point(base.getX(), base.getY(), base.getZ());
        h.assertTrue(floor.check(p, p) == FloorRoute.Cell.OPEN, "solid floor and water pass");
        level.setBlockAndUpdate(base.above(), Blocks.STONE.defaultBlockState());
        h.assertTrue(floor.check(p, p) == FloorRoute.Cell.BLOCKED, "head obstruction blocks");
        level.setBlockAndUpdate(base.above(), Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(base.below(), Blocks.WATER.defaultBlockState());
        h.assertTrue(floor.check(p, p) == FloorRoute.Cell.BLOCKED, "missing support blocks");
        var outside = new FloorRoute.Point(base.getX() + 2, base.getY(), base.getZ());
        h.assertTrue(floor.check(p, outside) == FloorRoute.Cell.BLOCKED, "outside corridor blocked");
        var distant = new FloorRoute.Point(base.getX() + 1000000, base.getY(), base.getZ());
        var wide = new TreadFloor(level, base.getX() - 1, distant.x(), base.getZ() - 1, base.getZ() + 1);
        h.assertFalse(level.hasChunk(distant.x() >> 4, distant.z() >> 4), "remote chunk is not loaded");
        h.assertTrue(wide.check(p, distant) == FloorRoute.Cell.PENDING, "unloaded chunk waits");
        h.succeed();
    }
}
