package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * You can walk out of the Wake Hall to the surface ({@link WakeStair}), against the Foundry the server built at
 * startup. The GameTest world is superflat, the worst case: the hall stands some ninety blocks above the land, so the
 * Foundry is heaped into a hill ({@link WakeGround#bury}, #1889) and the way out is down its slope. Run with {@code ./gradlew :exile-frontier:runGameTestServer}.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WakeStairGameTest {
    private static final int REACH = 78; // what the Foundry's build loads past the door

    private WakeStairGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theDoorLeadsToTheSurface(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CryoData cryo = CryoData.get(level.getServer());
        helper.assertTrue(!cryo.pods().isEmpty(), "the Foundry has no cryopods");
        int floor = cryo.pods().get(0).at().getY() - 1;
        BlockPos door = new BlockPos(0, floor + 1, WakeLibrary.SOUTH + 1);
        int land = FoundryBuilder.groundAt(level, 0, REACH);
        helper.assertTrue(Math.abs(floor - land) > 1, "the hall is level with the land, so this proves nothing");

        Set<BlockPos> seen = new HashSet<>(Set.of(door));
        Deque<BlockPos> queue = new ArrayDeque<>(seen);
        int nearest = Integer.MAX_VALUE;
        while (!queue.isEmpty()) {
            BlockPos at = queue.poll();
            nearest = Math.min(nearest, Math.abs(at.getY() - 1 - land));
            if (Math.max(Math.abs(at.getX()), Math.abs(at.getZ())) > FoundryLabyrinth.SPAN + 2
                    && level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK)) {
                helper.succeed();
                return;
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos to = at.relative(d).above(dy);
                    if (Math.abs(to.getX()) <= REACH && Math.abs(to.getZ()) <= REACH && !seen.contains(to)
                            && standable(level, to) && free(level, (dy > 0 ? at : to).above(dy == 0 ? 1 : 2))) {
                        seen.add(to);
                        queue.add(to);
                    }
                }
            }
        }
        helper.fail("no walking out of the Wake Hall: " + seen.size() + " places reached, the nearest " + nearest
                + " blocks from the land's height");
    }

    /** Room for feet and head over something to stand on (a fence or a parapet is not). */
    private static boolean standable(ServerLevel level, BlockPos feet) {
        BlockState under = level.getBlockState(feet.below());
        return free(level, feet) && free(level, feet.above()) && !(under.getBlock() instanceof WallBlock)
                && !under.getCollisionShape(level, feet.below()).isEmpty();
    }

    private static boolean free(ServerLevel level, BlockPos at) {
        return level.getBlockState(at).getCollisionShape(level, at).isEmpty();
    }
}
