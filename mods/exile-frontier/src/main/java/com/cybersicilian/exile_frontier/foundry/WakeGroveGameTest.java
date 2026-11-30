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

    private static BlockPos door(ServerLevel level, BlockPos near) {
        return new BlockPos(near.getX(), WakeGrove.surface(level, near.getX(), near.getZ()), near.getZ());
    }
}
