package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Slag Regent's accordion fist ({@link RegentPummel}): the bonk lands on a player standing well past the slam, after
 * the jabs and not before its wind-up is over; it keeps its aim when it throws one mid-stride and is shoved about; a wall
 * in its lane stops it short; and a Regent whose maul is broken has no fist to throw.
 *
 * <p>Each test is a batch of its own: a test that passes discards every entity within a block of its small "empty"
 * structure, and the Regent's lane runs far past it. Each spawns the Regent only once every chunk under its floor ticks
 * entities ({@link Arena#whenLoaded}: the 1-block template forces only its own chunk, so in a run whose origin falls
 * on a chunk's last column the Regent stood in an unforced chunk and never ticked, #2090), then waits for its first
 * tick, which builds its hitboxes and poses.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RegentPummelGameTest {
    private RegentPummelGameTest() {
    }

    /**
     * A stone floor wide enough for the Regent's lane and, once every chunk under it ticks entities, a Regent on it for
     * {@code body}, gone when the test ends, passed or failed.
     */
    private static void regent(GameTestHelper helper, Consumer<SlagRegentEntity> body) {
        for (int x = -6; x <= 8; x++) {
            for (int z = -4; z <= 16; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
        Arena.whenLoaded(helper, new BlockPos(-6, 0, -4), new BlockPos(8, 0, 16), () -> {
            SlagRegentEntity regent = helper.spawn(FrontierRegistries.SLAG_REGENT.get(), new BlockPos(1, 2, 1));
            TestEnd.then(helper, regent::discard);
            body.accept(regent);
        });
    }

    /** A player south of the Regent, a block inside the bonk's reach. */
    private static TestPlayer mark(GameTestHelper helper, SlagRegentEntity regent, String name) {
        return TestPlayers.spawn(helper, regent.position().add(0.0, 0.0, regent.pummel().reach() - 1.0), name);
    }

    private static void ready(GameTestHelper helper, SlagRegentEntity regent) {
        helper.assertTrue(regent.pummel().reach() > RegentPummel.MIN_RANGE + 1.0,
                "the bonk reaches " + regent.pummel().reach() + " blocks");
    }

    @GameTest(template = "empty", timeoutTicks = 160, batch = "regent_pummel_bonk")
    public static void bonkLandsPastTheSlam(GameTestHelper helper) {
        regent(helper, regent -> bonkLandsPastTheSlamWith(helper, regent));
    }

    private static void bonkLandsPastTheSlamWith(GameTestHelper helper, SlagRegentEntity regent) {
        TestPlayer[] player = new TestPlayer[1];
        helper.startSequence().thenWaitUntil(() -> ready(helper, regent)).thenExecute(() -> {
            player[0] = mark(helper, regent, "pummel_bonk");
            helper.assertTrue(regent.pummel().start(helper.getLevel(), player[0]), "the Regent would not pummel");
            helper.assertTrue(regent.pummel().busy(helper.getLevel().getGameTime()), "a pummel started but isn't busy");
        }).thenExecuteAfter(RegentPummel.BONK - 3, () -> helper.assertTrue(player[0].hits.isEmpty(),
                "hit " + player[0].hits.size() + " times before the bonk landed")).thenWaitUntil(() -> {
            helper.assertFalse(player[0].hits.isEmpty(), "the bonk missed a player " + regent.distanceTo(player[0])
                    + " blocks off in its lane (reach " + regent.pummel().reach() + ")");
            helper.assertTrue(player[0].hits.get(0).getEntity() == regent, "hit by " + player[0].hits.get(0));
        }).thenSucceed();
    }

    /**
     * The Regent's own tick throws the pummel while it strides at the player, and it is shoved one way and the other all
     * through the wind-up: neither its stride nor the shoves may turn it off its aim, so the bonk still lands. (Its
     * stride once turned it straight back at the player the tick it aimed, and a body that moved kept that facing, so
     * the fist, which runs off to its side, went past.)
     */
    @GameTest(template = "empty", timeoutTicks = 240, batch = "regent_pummel_stride")
    public static void bonkHoldsItsAimOnTheMove(GameTestHelper helper) {
        regent(helper, regent -> bonkHoldsItsAimOnTheMoveWith(helper, regent));
    }

    private static void bonkHoldsItsAimOnTheMoveWith(GameTestHelper helper, SlagRegentEntity regent) {
        TestPlayer[] player = new TestPlayer[1];
        boolean[] shove = new boolean[1];
        helper.onEachTick(() -> {
            if (player[0] == null || !regent.pummel().busy(helper.getLevel().getGameTime())) return;
            shove[0] = !shove[0]; // moving every tick, going nowhere
            regent.setDeltaMovement(shove[0] ? 0.03 : -0.03, regent.getDeltaMovement().y, 0.0);
        });
        helper.startSequence().thenWaitUntil(() -> ready(helper, regent)).thenExecute(() -> {
            player[0] = mark(helper, regent, "pummel_stride");
            regent.setTarget(player[0]);
        }).thenWaitUntil(() -> helper.assertTrue(regent.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4,
                "the Regent never strode at its target")).thenExecute(() -> regent.pummel().due()).thenWaitUntil(() ->
                helper.assertTrue(regent.pummel().busy(helper.getLevel().getGameTime()), "the Regent never pummelled"))
                .thenWaitUntil(() -> helper.assertFalse(player[0].hits.isEmpty(), "the bonk went wide of a player "
                        + regent.distanceTo(player[0]) + " blocks off (reach " + regent.pummel().reach() + ")"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 160, batch = "regent_pummel_wall")
    public static void wallInTheLaneStopsTheFist(GameTestHelper helper) {
        regent(helper, regent -> wallInTheLaneStopsTheFistWith(helper, regent));
    }

    private static void wallInTheLaneStopsTheFistWith(GameTestHelper helper, SlagRegentEntity regent) {
        TestPlayer[] player = new TestPlayer[1];
        List<BlockPos> wall = new ArrayList<>();
        TestEnd.then(helper, () -> wall.forEach(p -> helper.getLevel().removeBlock(p, false)));
        helper.startSequence().thenWaitUntil(() -> ready(helper, regent)).thenExecute(() -> {
            player[0] = mark(helper, regent, "pummel_wall");
            helper.assertTrue(regent.pummel().start(helper.getLevel(), player[0]), "the Regent would not pummel");
            // Across the lane, halfway from where the fist leaves its housing to the player, taller than the fist flies.
            Vec3 from = regent.parts().boneAt(RegentPummel.CLIP, RegentPummel.AIMED, "maul");
            Vec3 mid = from.add(player[0].position()).scale(0.5);
            Vec3 across = new Vec3(player[0].getZ() - from.z, 0.0, from.x - player[0].getX()).normalize();
            for (int s = -2; s <= 2; s++) {
                for (int h = 0; h < 5; h++) {
                    BlockPos p = BlockPos.containing(mid.x + across.x * s, regent.getY() + h, mid.z + across.z * s);
                    helper.getLevel().setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
                    wall.add(p);
                }
            }
        }).thenExecuteAfter(RegentPummel.BONK + 5, () -> helper.assertTrue(player[0].hits.isEmpty(),
                "the fist went through a wall: hit " + player[0].hits.size() + " times")).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "regent_pummel_maul")
    public static void brokenMaulCannotPummel(GameTestHelper helper) {
        regent(helper, regent -> helper.startSequence().thenWaitUntil(() -> ready(helper, regent)).thenExecute(() -> {
            TestPlayer player = mark(helper, regent, "pummel_maul");
            regent.parts().shatter("maul", true);
            helper.assertFalse(regent.pummel().start(helper.getLevel(), player), "pummelled with a broken maul");
        }).thenSucceed());
    }
}
