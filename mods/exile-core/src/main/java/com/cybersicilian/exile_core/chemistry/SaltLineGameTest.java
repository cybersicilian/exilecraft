package com.cybersicilian.exile_core.chemistry;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.gametest.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The salt line (#1126): sea salt sprinkles a line that joins its neighbour, a zombie finds no path across it in a
 * walled corridor while a pig does, and rain washes it away.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SaltLineGameTest {
    private SaltLineGameTest() {}

    @GameTest(template = "empty")
    public static void saltSprinklesAJoinedLine(GameTestHelper helper) {
        BlockPos a = new BlockPos(0, 1, 0), b = new BlockPos(1, 1, 0);
        Arena.open(helper, a, b);   // b is on the runner's barrier wall
        helper.setBlock(a.below(), Blocks.STONE);
        helper.setBlock(b.below(), Blocks.STONE);
        ServerPlayer p = MockPlayers.join(helper, "salt_sprinkler");
        ItemStack salt = new ItemStack(AlchemyRegistry.SEA_SALT.get(), 2);
        p.setItemInHand(InteractionHand.MAIN_HAND, salt);
        for (BlockPos at : new BlockPos[] {a, b}) {
            BlockPos floor = helper.absolutePos(at.below());
            p.gameMode.useItemOn(p, helper.getLevel(), salt, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false));
        }
        helper.assertBlockPresent(SaltLine.BLOCK.get(), a);
        helper.assertTrue(helper.getBlockState(a).getValue(SaltLineBlock.side(Direction.EAST)),
                "the first line joins the second: " + helper.getBlockState(a) + " beside " + helper.getBlockState(b) + ", salt left " + salt.getCount());
        helper.assertTrue(salt.isEmpty(), "each line takes one salt");
        MockPlayers.leave(p);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void zombieFindsNoPathAcrossTheLine(GameTestHelper helper) {
        Arena.forceLoad(helper, BlockPos.ZERO, new BlockPos(2, 2, 6));
        BlockPos target = corridor(helper);
        helper.setBlock(new BlockPos(1, 1, 3), SaltLine.BLOCK.get());
        Mob zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        Mob pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        pig.setPathfindingMalus(SaltLineBlock.WARD, 0.0f);
        helper.runAfterDelay(2, () -> {
            helper.assertFalse(reaches(zombie, helper.absolutePos(target)), "a zombie finds a path across salt");
            helper.assertTrue(reaches(pig, helper.absolutePos(target)), "a pig is stopped by salt");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", skyAccess = true)   // no barrier roof: rain reaches the line
    public static void rainWashesTheLineAway(GameTestHelper helper) {
        BlockPos at = new BlockPos(0, 1, 0);
        helper.setBlock(at.below(), Blocks.STONE);
        helper.setBlock(at, SaltLine.BLOCK.get());
        ServerLevel level = helper.getLevel();
        // setWeatherParameters only fades rain in over ticks; isRainingAt reads the rain level, so set it at once
        level.setWeatherParameters(0, 200, true, false);
        level.setRainLevel(1);
        BlockPos abs = helper.absolutePos(at);
        level.getBlockState(abs).randomTick(level, abs, level.getRandom());
        level.setWeatherParameters(6000, 0, false, false);
        level.setRainLevel(0);
        helper.assertBlockNotPresent(SaltLine.BLOCK.get(), at);
        helper.succeed();
    }

    /** A stone corridor one block wide along z 1-5, walled two high and capped, so the only way on is down the middle. */
    private static BlockPos corridor(GameTestHelper helper) {
        for (int z = 0; z <= 6; z++) for (int x = 0; x <= 2; x++) {
            helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            boolean wall = x != 1 || z == 0 || z == 6;
            for (int y = 1; y <= 2; y++) helper.setBlock(new BlockPos(x, y, z), wall ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }
        return new BlockPos(1, 1, 5);
    }

    private static boolean reaches(Mob mob, BlockPos target) {
        Path path = mob.getNavigation().createPath(target, 0);
        return path != null && path.canReach();
    }
}
