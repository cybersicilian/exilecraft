package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Slag Regent's Flue Barrage ({@link RegentOrgan}): every stack that draws lobs a jet, and the one aimed where a
 * player stands comes down on them, not before its ring fills; a choked stack throws nothing.
 *
 * <p>Each test is a batch of its own, as the Regent's other move tests are: its rings fall far past the small "empty"
 * structure a passing test clears. The timeouts leave 100 ticks for the held chunks to start ticking; every count the
 * tests assert runs from the Regent's landing, not from the test's start.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RegentOrganGameTest {
    /** The player stands this far south of the Regent. */
    private static final double OFF = 10.0;
    /** Ticks from the cue until every stack in the run has had its turn. */
    private static final int RUN_DONE = RegentOrgan.FIRST + (RegentOrgan.RUN.length - 1) * RegentOrgan.STEP + 1;

    private RegentOrganGameTest() {
    }

    /** A Regent on a stone floor wide enough for every ring round a player 10 blocks south, gone when the test ends. */
    private static SlagRegentEntity regent(GameTestHelper helper) {
        for (int x = -6; x <= 8; x++) {
            for (int z = -4; z <= 17; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
        // The runner keeps only the template's own chunk ticking, and the Regent stands a block east and south of it:
        // on a plot at a chunk's last column or row he is in the next chunk and never ticks, so he "has not landed",
        // and his jets fly ten blocks south either way (2026-12-15). The chunks round him are held for the test.
        ChunkHold.around(helper.getLevel(), new ChunkPos(helper.absolutePos(new BlockPos(1, 2, 1))), 1).untilEnd(helper);
        SlagRegentEntity regent = helper.spawn(FrontierRegistries.SLAG_REGENT.get(), new BlockPos(1, 2, 1));
        TestEnd.then(helper, regent::discard);
        TestEnd.then(helper, () -> jets(helper, regent).forEach(FlueJetProjectile::discard));
        return regent;
    }

    private static List<FlueJetProjectile> jets(GameTestHelper helper, SlagRegentEntity regent) {
        return helper.getLevel().getEntitiesOfClass(FlueJetProjectile.class, new AABB(regent.blockPosition()).inflate(40.0));
    }

    private static void ready(GameTestHelper helper, SlagRegentEntity regent) {
        helper.assertTrue(regent.tickCount > 2 && regent.onGround(), "the Regent has not landed: ticked "
                + regent.tickCount + ", on the ground " + regent.onGround() + ", at " + regent.position()
                + ", his chunk ticks entities " + helper.getLevel().isPositionEntityTicking(regent.blockPosition())
                + ", the test stands at " + helper.absolutePos(BlockPos.ZERO));
    }

    @GameTest(template = "empty", timeoutTicks = 220, batch = "regent_organ_lands")
    public static void jetLandsWhereThePlayerStood(GameTestHelper helper) {
        SlagRegentEntity regent = regent(helper);
        TestPlayer[] player = new TestPlayer[1];
        int lands = RegentOrgan.FIRST + RegentOrgan.flight(OFF);
        helper.startSequence().thenWaitUntil(() -> ready(helper, regent)).thenExecute(() -> {
            player[0] = TestPlayers.spawn(helper, regent.position().add(0.0, 0.0, OFF), "organ_lands");
            helper.assertTrue(regent.organ().start(helper.getLevel(), player[0]), "the Regent would not fire its organ");
            helper.assertTrue(regent.organ().busy(helper.getLevel().getGameTime()), "a barrage started but isn't busy");
        }).thenExecuteAfter(RUN_DONE, () -> {
            int n = jets(helper, regent).size();
            helper.assertTrue(n == RegentOrgan.RUN.length, n + " jets in the air from five open stacks");
        }).thenExecuteAfter(lands - RUN_DONE - 4, () -> helper.assertTrue(player[0].hits.isEmpty(),
                "burned " + player[0].hits.size() + " times before the first jet came down")).thenWaitUntil(() -> {
            helper.assertFalse(player[0].hits.isEmpty(), "no jet came down on the player");
            helper.assertTrue(player[0].hits.get(0).getEntity() == regent, "burned by " + player[0].hits.get(0));
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 220, batch = "regent_organ_choked")
    public static void chokedStackThrowsNoJet(GameTestHelper helper) {
        SlagRegentEntity regent = regent(helper);
        // Two stacks: one open to the sky, one capped. One outer stack draws, and the centre with it.
        BlockPos capped = new BlockPos(-4, 2, -3);
        helper.setBlock(capped, Blocks.STONE);
        regent.flues().set(List.of(helper.absolutePos(new BlockPos(6, 2, -3)), helper.absolutePos(capped)));
        helper.startSequence().thenWaitUntil(() -> {
            ready(helper, regent);
            helper.assertTrue(regent.drawing() == 1, regent.drawing() + " stacks draw");
        }).thenExecute(() -> {
            TestPlayer player = TestPlayers.spawn(helper, regent.position().add(0.0, 0.0, OFF), "organ_choked");
            helper.assertTrue(regent.organ().start(helper.getLevel(), player), "the Regent would not fire its organ");
        }).thenExecuteAfter(RUN_DONE, () -> {
            int n = jets(helper, regent).size();
            helper.assertTrue(n == 2, n + " jets from one open stack and the centre");
        }).thenSucceed();
    }
}
