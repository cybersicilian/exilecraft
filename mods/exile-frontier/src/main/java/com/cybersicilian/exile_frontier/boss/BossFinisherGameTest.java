package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFinisher.State;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Boss finishers ({@link BossFinisher}, docs/bosses/finishers.md), on the Slag Regent: a spent player in its grip ring
 * is gripped when the ring fills and dies when the hold ends; a healthy one is never marked; and each way out lets go
 * (stepping out, healing over the line, a hard hit, the gripping part broken, its verb). Each test is a batch of its
 * own and waits for the Regent's first tick, which builds its hitboxes; each passing test takes its Regent and
 * player away again. Its floor's chunks are held while it runs: the GameTest server has no real players, so only
 * forced chunks are sure to tick entities (#2090).
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BossFinisherGameTest {
    private static final int TELL = BossFinisher.Rung.MID.tell, HOLD = BossFinisher.Rung.MID.hold;

    private BossFinisherGameTest() {
    }

    private static SlagRegentEntity regent(GameTestHelper helper) {
        for (int x = -6; x <= 8; x++) {
            for (int z = -6; z <= 12; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
        ChunkPos from = new ChunkPos(helper.absolutePos(new BlockPos(-6, 1, -6)));
        ChunkPos to = new ChunkPos(helper.absolutePos(new BlockPos(8, 1, 12)));
        force(helper.getLevel(), from, to, true);
        SlagRegentEntity regent = helper.spawn(FrontierRegistries.SLAG_REGENT.get(), new BlockPos(1, 2, 1));
        TestEnd.then(helper, () -> {
            regent.discard();
            force(helper.getLevel(), from, to, false);
        });
        return regent;
    }

    private static void force(ServerLevel level, ChunkPos a, ChunkPos b, boolean forced) {
        for (int x = Math.min(a.x, b.x); x <= Math.max(a.x, b.x); x++) {
            for (int z = Math.min(a.z, b.z); z <= Math.max(a.z, b.z); z++) level.setChunkForced(x, z, forced);
        }
    }

    /** A player at the middle of the Regent's grip ring, at a fifth of their health. */
    private static TestPlayer spent(GameTestHelper helper, SlagRegentEntity regent, String name) {
        TestPlayer p = TestPlayers.spawn(helper, regent.position().add(0.0, 0.0, 2.2), name);
        p.setHealth(p.getMaxHealth() * 0.2F);
        return p;
    }

    /** A spent player marked once the Regent has ticked; the test goes on from the mark. */
    private static GameTestSequence marked(GameTestHelper helper, Marked m, String name) {
        return helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(m.regent.tickCount > 0, "the Regent hasn't ticked"))
                .thenExecute(() -> {
                    m.player = spent(helper, m.regent, name);
                    helper.assertTrue(m.finisher().mark(helper.getLevel(), m.player), "a spent player wasn't marked");
                    helper.assertTrue(m.regent.windingUp(), "a marking Regent isn't busy");
                });
    }

    /** Takes the test's Regent and player out of the level. */
    private static void clear(SlagRegentEntity regent, TestPlayer player) {
        regent.discard();
        if (player != null) TestPlayers.remove(player);
    }

    private static final class Marked {
        final SlagRegentEntity regent;
        TestPlayer player;

        Marked(SlagRegentEntity regent) {
            this.regent = regent;
        }

        BossFinisher finisher() {
            return regent.finisher();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "finisher_kills")
    public static void spentPlayerInTheRingIsGrippedThenFinished(GameTestHelper helper) {
        SlagRegentEntity regent = regent(helper);
        TestPlayer[] p = new TestPlayer[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(regent.tickCount > 0, "the Regent hasn't ticked"))
                .thenExecute(() -> {
                    p[0] = spent(helper, regent, "finisher_kill");
                    helper.assertTrue(regent.finisher().mark(helper.getLevel(), p[0]), "a spent player wasn't marked");
                })
                .thenExecuteAfter(TELL - 2, () -> helper.assertTrue(regent.finisher().state() == State.MARK,
                        "gripped before the ring filled: " + regent.finisher().state()))
                .thenExecuteAfter(4, () -> {
                    helper.assertTrue(regent.finisher().state() == State.HOLD, "not gripped: " + regent.finisher().state());
                    helper.assertTrue(BossFinisher.pinned(p[0]), "a gripped player isn't pinned");
                    helper.assertTrue(p[0].position().distanceTo(regent.finisher().gripAt()) < 0.5,
                            "held " + p[0].position().distanceTo(regent.finisher().gripAt()) + " blocks from the grip");
                })
                .thenExecuteAfter(HOLD - 8, () -> helper.assertTrue(p[0].isAlive(), "killed before the hold ended"))
                .thenWaitUntil(() -> helper.assertFalse(p[0].isAlive(), "the hold ended and they live"))
                .thenExecute(() -> {
                    helper.assertFalse(BossFinisher.pinned(p[0]), "still pinned after the kill");
                    helper.assertFalse(regent.finisher().busy(), "still busy after the kill");
                    clear(regent, p[0]);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = "finisher_healthy")
    public static void aHealthyPlayerIsNeverMarked(GameTestHelper helper) {
        SlagRegentEntity regent = regent(helper);
        TestPlayer[] p = new TestPlayer[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(regent.tickCount > 0, "the Regent hasn't ticked"))
                .thenExecute(() -> {
                    p[0] = TestPlayers.spawn(helper, regent.position().add(0.0, 0.0, 2.2), "finisher_healthy");
                    p[0].setHealth(p[0].getMaxHealth() * 0.3F);
                    helper.assertFalse(regent.finisher().mark(helper.getLevel(), p[0]), "marked a player over the line");
                })
                .thenExecuteAfter(20, () -> {
                    helper.assertFalse(regent.finisher().busy(), "found a finisher anyway");
                    clear(regent, p[0]);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "finisher_step_out")
    public static void steppingOutOfTheRingEscapes(GameTestHelper helper) {
        Marked m = new Marked(regent(helper));
        marked(helper, m, "finisher_step_out")
                .thenExecuteAfter(TELL / 2, () -> m.player.moveTo(m.regent.getX(), m.regent.getY(), m.regent.getZ() + 9.0))
                .thenExecuteAfter(TELL / 2 + 6, () -> {
                    // The grip closed on nothing: no hold, no stagger, nobody pinned.
                    helper.assertTrue(m.finisher().state() == State.IDLE, "stepped out, and still " + m.finisher().state());
                    helper.assertFalse(BossFinisher.pinned(m.player), "stepped out and pinned");
                    helper.assertTrue(m.player.isAlive(), "stepped out and dead");
                })
                .thenExecute(() -> clear(m.regent, m.player))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "finisher_healed")
    public static void healingOverTheLineFrees(GameTestHelper helper) {
        Marked m = new Marked(regent(helper));
        marked(helper, m, "finisher_healed")
                .thenExecuteAfter(5, () -> m.player.setHealth(m.player.getMaxHealth()))
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(m.finisher().state() == State.STAGGER, "healed, still marked: " + m.finisher().state());
                    m.player.setHealth(m.player.getMaxHealth() * 0.2F);
                    helper.assertFalse(m.finisher().mark(helper.getLevel(), m.player), "re-marked a player it had spared");
                })
                .thenExecute(() -> clear(m.regent, m.player))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "finisher_hard_hit")
    public static void aHardHitFreesTheHeld(GameTestHelper helper) {
        Marked m = new Marked(regent(helper));
        marked(helper, m, "finisher_hard_hit")
                .thenExecuteAfter(TELL + 2, () -> {
                    helper.assertTrue(m.finisher().state() == State.HOLD, "not gripped: " + m.finisher().state());
                    m.regent.hurt(m.regent.damageSources().magic(), m.regent.getMaxHealth() * 0.1F);
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(m.finisher().state() == State.STAGGER, "a hard hit didn't free them: " + m.finisher().state());
                    helper.assertFalse(BossFinisher.pinned(m.player), "freed, still pinned");
                    helper.assertTrue(m.player.isAlive(), "freed and dead");
                })
                .thenExecute(() -> clear(m.regent, m.player))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "finisher_grip_part")
    public static void breakingTheMaulFreesTheHeld(GameTestHelper helper) {
        Marked m = new Marked(regent(helper));
        marked(helper, m, "finisher_grip_part")
                .thenExecuteAfter(TELL + 2, () -> m.regent.parts().shatter("maul", true))
                .thenExecuteAfter(2, () -> helper.assertTrue(m.finisher().state() == State.STAGGER,
                        "the maul broke and it holds on: " + m.finisher().state()))
                .thenExecute(() -> clear(m.regent, m.player))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "finisher_verb")
    public static void itsVerbFreesTheHeld(GameTestHelper helper) {
        Marked m = new Marked(regent(helper));
        marked(helper, m, "finisher_verb")
                .thenExecuteAfter(TELL + 2, () -> m.finisher().free())
                .thenExecuteAfter(2, () -> helper.assertTrue(m.finisher().state() == State.STAGGER,
                        "its verb landed and it holds on: " + m.finisher().state()))
                .thenExecute(() -> clear(m.regent, m.player))
                .thenSucceed();
    }
}
