package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.Fall;
import com.cybersicilian.exile_frontier.boss.parts.Gait;
import com.cybersicilian.exile_frontier.boss.parts.Limbs;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A wounded boss's moving latch ({@link Gait#moving}, #2738): a Foundry Keeper down on its left knee hobbles east, and
 * from its first push it counts as coming forward on every tick of three whole strides, through each wait on its knee
 * while the good foot steps through (11 ticks in its hobble, past the plain {@link Gait#STILL}). Before the latch took
 * the stride's longest wait it dropped to "still" for a tick each stride, and its clips stuttered from hobble to kneel.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GaitLatchGameTest {
    /** The floor's corners, relative: a lane east for the hobble. */
    private static final BlockPos FROM = new BlockPos(-6, 1, -6);
    private static final BlockPos TO = new BlockPos(40, 1, 6);
    /** Whole strides it must hold its stride through. */
    private static final int STRIDES = 3;

    private GaitLatchGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "gait_latch")
    public static void hobbleHoldsItsStride(GameTestHelper helper) {
        Arena.forceLoad(helper, FROM, TO);
        Arena.open(helper, FROM.above(), TO.above(12));
        for (BlockPos p : BlockPos.betweenClosed(FROM, TO)) helper.setBlock(p, Blocks.STONE);
        FoundryKeeperEntity keeper = helper.spawn(FrontierRegistries.FOUNDRY_KEEPER.get(), new BlockPos(0, 2, 0));
        TestEnd.then(helper, keeper::discard);
        BlockPos goal = helper.absolutePos(new BlockPos(TO.getX() + 20, 2, 0));
        boolean[] watching = {false};
        int[] held = {0}, need = {0};
        String[] dropped = {null};
        helper.onEachTick(() -> {
            if (!keeper.isAlive()) return;
            keeper.getMoveControl().setWantedPosition(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, 1.0);
            Gait gait = keeper.gait();
            if (!watching[0] || dropped[0] != null || gait == null) return;
            if (gait.moving()) held[0]++;
            else dropped[0] = "counted still " + held[0] + " ticks into its hobble (latch " + gait.still()
                    + " ticks, longest wait " + (gait.stride() == null ? "none" : gait.stride().pause()) + ")";
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(keeper.onGround() && !keeper.parts().hitboxes().isEmpty(),
                        "the Keeper's hitboxes aren't built yet"))
                .thenExecute(() -> keeper.parts().shatter("left_shin", false))
                .thenWaitUntil(() -> {
                    Gait gait = keeper.gait();
                    helper.assertTrue(gait != null && gait.stance() == Limbs.Stance.KNEEL, "the Keeper isn't down on a knee");
                    Fall.Stride stride = gait.stride();
                    helper.assertTrue(stride != null, "the Keeper has no hobble in its gait file");
                    helper.assertTrue(gait.moving(), "the Keeper hasn't set off");
                    need[0] = STRIDES * stride.ticks();
                    watching[0] = true;
                })
                .thenWaitUntil(() -> helper.assertTrue(dropped[0] != null || held[0] >= need[0],
                        "hobbling: " + held[0] + " of " + need[0] + " ticks"))
                .thenExecute(() -> {
                    if (dropped[0] != null) helper.fail(dropped[0]);
                })
                .thenSucceed();
    }
}
