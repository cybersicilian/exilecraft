package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Slag Regent's jump smash ({@link RegentLeap}): it lands on a player standing well past the fist, not before its
 * wind-up is over, with its body inside the ring it marked; a player who walks out of the ring in time is not hit; and it
 * won't leap through a wall.
 *
 * <p>Each test is a batch of its own, as the pummel's are: the Regent leaps far past the small "empty" structure. Each
 * waits for the Regent's first tick, which builds its hitboxes and poses.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RegentLeapGameTest {
    /** How far south of the Regent the player stands: inside the leap's range. */
    private static final double OFF = 12.0;

    private RegentLeapGameTest() {
    }

    /** A Regent on a stone floor wide enough for its leap, gone when the test ends, passed or failed. */
    private static SlagRegentEntity regent(GameTestHelper helper) {
        for (int x = -8; x <= 10; x++) {
            for (int z = -4; z <= 20; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
        SlagRegentEntity regent = helper.spawn(FrontierRegistries.SLAG_REGENT.get(), new BlockPos(1, 2, 1));
        TestEnd.then(helper, regent::discard);
        return regent;
    }

    private static void ready(GameTestHelper helper, SlagRegentEntity regent) {
        helper.assertTrue(regent.onGround() && regent.parts().boneAt(RegentLeap.CLIP, RegentLeap.LANDS, "maul") != null,
                "the Regent's hitboxes have no jump_smash clip yet");
    }

    @GameTest(template = "empty", timeoutTicks = 120, batch = "regent_leap_lands")
    public static void leapLandsOnTheRing(GameTestHelper helper) {
        SlagRegentEntity regent = regent(helper);
        TestPlayer[] player = new TestPlayer[1];
        Vec3[] ring = new Vec3[1];
        helper.startSequence().thenWaitUntil(() -> ready(helper, regent)).thenExecute(() -> {
            player[0] = TestPlayers.spawn(helper, regent.position().add(0.0, 0.0, OFF), "leap_lands");
            ring[0] = player[0].position();
            helper.assertTrue(regent.leap().start(helper.getLevel(), player[0]), "the Regent would not leap");
        }).thenExecuteAfter(RegentLeap.LANDS - 3, () -> helper.assertTrue(player[0].hits.isEmpty(),
                "hit " + player[0].hits.size() + " times before the maul landed")).thenWaitUntil(() -> {
            helper.assertFalse(player[0].hits.isEmpty(), "the jump smash missed; the Regent came down "
                    + Math.hypot(regent.getX() - ring[0].x, regent.getZ() - ring[0].z) + " blocks from the ring");
            helper.assertTrue(player[0].hits.get(0).getEntity() == regent, "hit by " + player[0].hits.get(0));
        }).thenExecute(() -> {
            double off = Math.hypot(regent.getX() - ring[0].x, regent.getZ() - ring[0].z);
            helper.assertTrue(off <= RegentLeap.RADIUS, "it came down " + off + " blocks from the ring's middle");
            helper.assertFalse(regent.leap().flying(), "still flying after the blow");
            helper.assertFalse(regent.isNoGravity(), "left without gravity after it landed");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 120, batch = "regent_leap_dodge")
    public static void walkingOutOfTheRingIsSafe(GameTestHelper helper) {
        SlagRegentEntity regent = regent(helper);
        TestPlayer[] player = new TestPlayer[1];
        helper.startSequence().thenWaitUntil(() -> ready(helper, regent)).thenExecute(() -> {
            player[0] = TestPlayers.spawn(helper, regent.position().add(0.0, 0.0, OFF), "leap_dodge");
            helper.assertTrue(regent.leap().start(helper.getLevel(), player[0]), "the Regent would not leap");
        }).thenExecuteAfter(15, () -> player[0].teleportTo(player[0].getX() + RegentLeap.RADIUS + 3.0, player[0].getY(),
                player[0].getZ())).thenExecuteAfter(RegentLeap.LANDS, () -> helper.assertTrue(player[0].hits.isEmpty(),
                "hit " + player[0].hits.size() + " times after walking out of the ring")).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "regent_leap_wall")
    public static void noLeapThroughAWall(GameTestHelper helper) {
        SlagRegentEntity regent = regent(helper);
        List<BlockPos> wall = new ArrayList<>();
        TestEnd.then(helper, () -> wall.forEach(p -> helper.getLevel().removeBlock(p, false)));
        helper.startSequence().thenWaitUntil(() -> ready(helper, regent)).thenExecute(() -> {
            TestPlayer player = TestPlayers.spawn(helper, regent.position().add(0.0, 0.0, OFF), "leap_wall");
            // Across the way, halfway there, taller than the arc climbs.
            for (int x = -4; x <= 4; x++) {
                for (int h = 0; h < 12; h++) {
                    BlockPos p = BlockPos.containing(regent.getX() + x, regent.getY() + h, regent.getZ() + OFF / 2);
                    helper.getLevel().setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
                    wall.add(p);
                }
            }
            helper.assertFalse(regent.leap().start(helper.getLevel(), player), "leapt through a wall");
            helper.assertFalse(regent.leap().busy(helper.getLevel().getGameTime()), "busy after refusing to leap");
        }).thenSucceed();
    }
}
