package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LoadedSearchGameTest {
    private LoadedSearchGameTest() {}

    @GameTest(template = "empty")
    public static void loadedSearchKeepsTiesAndSeesChanges(GameTestHelper h) {
        BlockPos centre = new BlockPos(3, 2, 3);
        var from = h.absolutePos(centre);
        var world = h.getLevel();
        h.setBlock(centre.east(), Blocks.GOLD_BLOCK);
        h.setBlock(centre.west(), Blocks.GOLD_BLOCK);
        var expected = BlockPos.findClosestMatch(from, 3, 2, p -> world.getBlockState(p).is(Blocks.GOLD_BLOCK));
        var actual = LoadedBlockSearch.closest(world, from, 3, 2, state -> state.is(Blocks.GOLD_BLOCK));
        h.assertTrue(actual.isPresent() && actual.equals(expected), "vanilla tie order");
        var other = LoadedBlockSearch.closest(world, from, 3, 2,
                state -> state.is(Blocks.GOLD_BLOCK), p -> !p.equals(actual.get()));
        h.assertTrue(other.isPresent() && !other.equals(actual), "respect position filters");
        h.setBlock(centre.east(), Blocks.AIR);
        h.setBlock(centre.west(), Blocks.AIR);
        h.assertTrue(LoadedBlockSearch.closest(world, from, 3, 2, state -> state.is(Blocks.GOLD_BLOCK)).isEmpty(),
                "no stale positive after removal");
        BlockPos far = new BlockPos(-3000001, world.getMinBuildHeight(), -3000001);
        h.assertTrue(!world.isLoaded(far), "fixture must be cold");
        h.assertTrue(LoadedBlockSearch.closest(world, far, 16, 8, state -> true).isEmpty()
                && !world.isLoaded(far), "skip unloaded chunks");
        h.succeed();
    }
}
