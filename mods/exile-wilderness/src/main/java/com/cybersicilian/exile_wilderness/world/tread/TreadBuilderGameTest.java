package com.cybersicilian.exile_wilderness.world.tread;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class TreadBuilderGameTest {
    private TreadBuilderGameTest() {}

    @GameTest(template = "empty")
    public static void unknownProvenanceNeverPaves(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos p = h.absolutePos(new BlockPos(2, 2, 2));
        for (BlockPos at : List.of(p, p.east())) {
            level.setBlockAndUpdate(at.below(), Blocks.GRAVEL.defaultBlockState());
            level.setBlockAndUpdate(at, Blocks.WATER.defaultBlockState());
            level.setBlockAndUpdate(at.above(), Blocks.WATER.defaultBlockState());
        }
        TreadFloor floor = new TreadFloor(level, p.getX() - 4, p.getX() + 4, p.getZ() - 4, p.getZ() + 4);
        List<BlockPos> path = List.of(p, p.east());
        h.assertFalse(TreadBuilder.install(level, floor, path, 0), "unknown gravel provenance is refused");
        h.assertTrue(level.getBlockState(p.below()).is(Blocks.GRAVEL), "natural-looking floor untouched");
        h.assertTrue(level.getBlockState(p).is(Blocks.WATER), "water and potential lamp site untouched");
        level.setBlockAndUpdate(p.east().above(), Blocks.STONE.defaultBlockState());
        h.assertFalse(TreadBuilder.install(level, floor, path, 1), "obstacle prevents paving");
        h.assertTrue(level.getBlockState(p.east().below()).is(Blocks.GRAVEL), "obstructed floor untouched");
        h.succeed();
    }
}
