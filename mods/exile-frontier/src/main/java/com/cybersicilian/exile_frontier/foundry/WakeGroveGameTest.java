package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Wake Hall's door always opens onto grass and trees (#213). The GameTest world is bare superflat (grass blocks,
 * no plants, no trees), the worst case short of open water, so the grove has to be planted. Run with
 * {@code ./gradlew :exile-frontier:runGameTestServer}.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WakeGroveGameTest {
    private WakeGroveGameTest() {
    }

    @GameTest(template = "empty")
    public static void bareGroundGetsAGrove(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Well away from the other tests' plots, so the grove and its survey touch nothing of theirs.
        BlockPos door = door(level, helper.absolutePos(BlockPos.ZERO).offset(600, 0, 0));
        helper.assertFalse(WakeGrove.survey(level, door, WakeGrove.REACH).enough(), "the test ground already has a grove");
        WakeGrove.Survey after = WakeGrove.ensure(level, door);
        helper.assertTrue(after.grass() >= WakeGrove.MIN_GRASS, "only " + after.grass() + " grass by the door");
        helper.assertTrue(after.trees() >= WakeGrove.MIN_TREES, "only " + after.trees() + " trees by the door");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void waterGetsAGrove(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos door = door(level, helper.absolutePos(BlockPos.ZERO).offset(-600, 0, 0));
        // A lake where the grove goes: the pad has to be built up out of it.
        for (BlockPos p : BlockPos.betweenClosed(door.offset(-12, -2, 0), door.offset(12, -1, 24))) {
            level.setBlock(p, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        WakeGrove.Survey after = WakeGrove.ensure(level, door);
        helper.assertTrue(after.enough(), "grove over water: " + after);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void bareRoadDoesNotCountAndNothingIsOverwritten(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos door = door(level, h.absolutePos(BlockPos.ZERO).offset(0, 0, 600));
        int first = WakeRoad.START - WakeLibrary.SOUTH;
        for (int i = 0; i < 12; i++) {
            level.setBlock(door.offset(i % 5 - 2, 0, first + i / 5), Blocks.SHORT_GRASS.defaultBlockState(),
                    Block.UPDATE_CLIENTS);
        }
        h.assertTrue(WakeGrove.survey(level, door, WakeGrove.REACH).grass() == 0, "counted a soon-cleared road");
        for (int i = 0; i < 12; i++) {
            level.setBlock(door.offset(i % 5 - 2, 0, first + i / 5), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        var upper = Blocks.TALL_GRASS.defaultBlockState().setValue(
                net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER);
        h.assertFalse(WakeGrove.isFibre(upper), "an upper half became a second trial");
        BlockPos post = door.offset(3, 0, first);
        level.setBlock(post, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(post.east(), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        var repaired = WakeGrove.afterBuilding(level, door);
        h.assertTrue(repaired.grass() == WakeGrove.MIN_GRASS, "wrong amount of conditional planting: " + repaired);
        h.assertTrue(level.getBlockState(post).is(Blocks.STONE) && level.getBlockState(post.east()).is(Blocks.WATER),
                "replaced a structure or water");
        h.assertTrue(level.isEmptyBlock(door.south(first)), "planted in the road");
        h.succeed();
    }

    private static BlockPos door(ServerLevel level, BlockPos near) {
        return new BlockPos(near.getX(), WakeGrove.surface(level, near.getX(), near.getZ()), near.getZ());
    }
}
