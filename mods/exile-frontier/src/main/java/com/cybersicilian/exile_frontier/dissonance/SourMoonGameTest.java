package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Sour Moon's push (#1172), headless: a pushed pack is shardlings marked as pushed that can open doors, a
 * shardling of any other night cannot, and with no Dissonance near there is no bearing to push along.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SourMoonGameTest {
    private SourMoonGameTest() {}

    @GameTest(template = "empty", batch = "sour_moon")
    public static void thePushedPackTriesDoors(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(3, 1, 3));
        for (BlockPos p : BlockPos.betweenClosed(floor.offset(-3, 0, -3), floor.offset(3, 0, 3))) {
            level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
        }
        List<ShardlingEntity> pack = SourMoon.push(level, floor.above(), 3);
        helper.assertTrue(pack.size() == 3, "the push set down " + pack.size() + " shardlings, not 3");
        for (ShardlingEntity shardling : pack) {
            helper.assertTrue(shardling.getPersistentData().getBoolean(SourMoon.PUSHED), "a pushed shardling is unmarked");
            helper.assertTrue(shardling.getNavigation() instanceof GroundPathNavigation ground && ground.canOpenDoors(),
                    "a pushed shardling cannot open doors");
        }
        ShardlingEntity plain = Shardlings.SHARDLING.get().create(level);
        helper.assertTrue(plain != null && !(plain.getNavigation() instanceof GroundPathNavigation ground
                && ground.canOpenDoors()), "a shardling of a plain night opens doors");
        helper.assertTrue(SourMoon.toward(level, floor) == null, "a bearing was found with no Dissonance near");
        helper.assertTrue(!SourMoon.over(level), "a Sour Moon is over the test level");
        for (ShardlingEntity shardling : pack) shardling.discard();
        helper.succeed();
    }
}
