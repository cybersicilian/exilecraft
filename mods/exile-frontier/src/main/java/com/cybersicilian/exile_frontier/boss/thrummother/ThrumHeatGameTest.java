package com.cybersicilian.exile_frontier.boss.thrummother;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The heat ball, headless (#2651): a Dissonant third-phase queen alternates heat and strike dances; a ball slows its
 * victim and breaks on four hits from anyone, or as its victim steps into smoke; left alone it falls apart after 100
 * ticks having dealt no more than about 27% of the victim's health.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ThrumHeatGameTest {
    /** The plan's ceiling: 3% to 8% a second over five seconds, 27.5%. */
    private static final float MOST = 0.275F;

    private ThrumHeatGameTest() {
    }

    private static Supplier<ThrummotherEntity> queen(GameTestHelper helper, Vec3 c) {
        ChunkHold.around(helper.getLevel(), new ChunkPos(BlockPos.containing(c)), 2).untilEnd(helper);
        return ThrumGameTest.queen(helper, c);
    }

    private static List<ThrumHeatBallEntity> balls(ServerLevel level, Vec3 c) {
        return level.getEntitiesOfClass(ThrumHeatBallEntity.class, new AABB(c, c).inflate(24.0));
    }

    /** In phase three of a Dissonant world her dances alternate: heat, strike, heat. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "thrummother_heat_turns")
    public static void heatAndStrikeAlternate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 c = ThrumGameTest.floor(helper);
        Supplier<ThrummotherEntity> queen = queen(helper, c);
        TestPlayer target = TestPlayers.spawn(helper, c.add(ThrumDance.along(6).scale(6.0)), "heat_target");
        helper.startSequence()
                .thenExecute(() -> {
                    ThrummotherEntity q = queen.get();
                    q.wakeForTest();
                    q.resonanceForTest(Resonance.Mode.DISSONANT);
                    q.setHealth(q.getMaxHealth() * 0.24F);
                })
                .thenWaitUntil(() -> helper.assertTrue(queen.get().phase() == 3 && queen.get().curtains().count() == 2,
                        "phase " + queen.get().phase() + ", curtains " + queen.get().curtains().count()))
                .thenExecute(() -> {
                    ThrummotherEntity q = queen.get();
                    q.heat().end(level);
                    q.heat().danced(false); // whatever she danced on her own: the next is heat
                    boolean[] kinds = new boolean[3];
                    for (int i = 0; i < kinds.length; i++) {
                        q.dance().stop();
                        helper.assertTrue(q.dance().at(level, target), "no spoke was clear for dance " + i);
                        kinds[i] = q.dance().heat();
                    }
                    q.dance().stop();
                    helper.assertTrue(kinds[0] && !kinds[1] && kinds[2], "the dances ran heat " + kinds[0] + ", "
                            + kinds[1] + ", " + kinds[2]);
                })
                .thenSucceed();
    }

    /** Four hits from anyone break the ball, and its victim's speed comes back. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "thrummother_heat_hits")
    public static void ballBreaksOnFourHits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 c = ThrumGameTest.floor(helper);
        Supplier<ThrummotherEntity> queen = queen(helper, c);
        TestPlayer victim = TestPlayers.spawn(helper, c.add(6.0, 0.0, 0.0), "heat_victim");
        TestPlayer friend = TestPlayers.spawn(helper, c.add(8.0, 0.0, 0.0), "heat_friend");
        double speed = victim.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.startSequence()
                .thenExecute(() -> {
                    queen.get().wakeForTest();
                    queen.get().heat().start(level, victim);
                    helper.assertTrue(balls(level, c).size() == 1, "no ball formed");
                    double slowed = victim.getAttributeValue(Attributes.MOVEMENT_SPEED);
                    helper.assertTrue(Math.abs(slowed - speed * 0.8) < 1.0E-4, "the victim moves at " + slowed + ", not 80%");
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    ThrumHeatBallEntity ball = balls(level, c).get(0);
                    helper.assertTrue(ball.getBoundingBox().contains(victim.position().add(0.0, 0.9, 0.0)),
                            "the ball isn't round its victim");
                    for (int i = 0; i < ThrumHeat.BREAKS - 1; i++) ball.hurt(level.damageSources().playerAttack(friend), 1.0F);
                    ball.hurt(level.damageSources().playerAttack(victim), 1.0F); // the victim's own swing counts
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertFalse(queen.get().heat().up(), "the ball held after four hits");
                    helper.assertTrue(balls(level, c).isEmpty(), "the ball's body is still there");
                    helper.assertTrue(Math.abs(victim.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed) < 1.0E-4,
                            "the victim is still slowed");
                })
                .thenSucceed();
    }

    /** The victim steps into a lit pot's smoke: the ball comes apart. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "thrummother_heat_smoke")
    public static void ballBreaksInSmoke(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 c = ThrumGameTest.floor(helper);
        BlockPos pot = RoyalChamber.pot(BlockPos.containing(c), 0);
        level.setBlock(pot, ThrumRegistry.SMOKE_POT.get().defaultBlockState(), 3);
        Supplier<ThrummotherEntity> queen = queen(helper, c);
        TestPlayer victim = TestPlayers.spawn(helper, c.add(ThrumDance.along(6).scale(10.0)), "heat_smoked");
        helper.startSequence()
                .thenExecute(() -> {
                    ThrummotherEntity q = queen.get();
                    q.wakeForTest();
                    q.chamber().open();
                    q.heat().start(level, victim);
                    ThrumChamberBlocks.SmokePot.light(level, pot, null);
                })
                .thenIdle(2)
                .thenExecute(() -> helper.assertTrue(queen.get().heat().up(), "the ball broke away from the smoke"))
                .thenExecute(() -> victim.moveTo(Vec3.atBottomCenterOf(pot).add(1.0, 0.0, 0.0)))
                .thenIdle(2)
                .thenExecute(() -> helper.assertFalse(queen.get().heat().up(), "the ball held in smoke"))
                .thenSucceed();
    }

    /** Left alone it lasts 100 ticks and deals no more than about 27% of the victim's health. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "thrummother_heat_most")
    public static void ballNeverPastTwentySeven(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 c = ThrumGameTest.floor(helper);
        Supplier<ThrummotherEntity> queen = queen(helper, c);
        // out of her reach (24), so nothing of hers but the ball touches the victim
        TestPlayer victim = TestPlayers.spawn(helper, c.add(ThrummotherEntity.PRESENT + 4.0, 0.0, 0.0), "heat_endured");
        float[] before = {0.0F};
        long[] began = {0L};
        helper.startSequence()
                .thenExecute(() -> {
                    queen.get().wakeForTest();
                    before[0] = victim.getHealth();
                    began[0] = level.getGameTime();
                    queen.get().heat().start(level, victim);
                })
                .thenWaitUntil(() -> helper.assertFalse(queen.get().heat().up(), "the ball is still up"))
                .thenExecute(() -> {
                    long lasted = level.getGameTime() - began[0];
                    helper.assertTrue(lasted >= ThrumHeat.LIFE && lasted <= ThrumHeat.LIFE + 2, "it lasted " + lasted + " ticks");
                    float share = queen.get().heat().dealt(), lost = (before[0] - victim.getHealth()) / victim.getMaxHealth();
                    helper.assertTrue(share > 0.27F && share <= MOST + 1.0E-4F, "it dealt " + share + " of the victim's health");
                    helper.assertTrue(lost <= MOST + 1.0E-4F, "the victim lost " + lost + " of their health");
                })
                .thenSucceed();
    }
}
