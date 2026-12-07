package com.cybersicilian.exile_frontier.boss.thrummother;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Thrummother, headless (docs/bosses/04-thrummother.md § GameTests): 1, a dance along spoke b with n buzzes lands
 * its circle on spoke b, {@code 4n - 2} blocks out, exactly {@code 42 + 8n} ticks after its turn; 4, the curtain turns
 * 30 degrees in 40 ticks, reverses on a pipe and opens where a strike peeled (parting at smoke waits for the pots,
 * #2580); 8, a Dissonant queen stands two curtains at 25% and floods band 3, and a Hollow one dances one spoke further
 * the way you dodged twice (the sealed door waits for the chamber, #2580); 9, no player takes two hits of 20% or more
 * within 20 ticks. Each is a batch of its own, its queen woken by hand with nobody near.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ThrumGameTest {
    private ThrumGameTest() {
    }

    private static final int SPOKE = 4, BUZZES = 3;

    /** Her queen at the template's floor, woken by hand; the supplier finds her again each time (a wait retries it). */
    private static Supplier<ThrummotherEntity> queen(GameTestHelper helper, Vec3 c) {
        ServerLevel level = helper.getLevel();
        AABB around = new AABB(c, c).inflate(24.0);
        ThrummotherEntity made = FrontierRegistries.THRUMMOTHER.get().create(level);
        helper.assertTrue(made != null, "no Thrummother made");
        made.moveTo(c.x, c.y, c.z, 0.0F, 0.0F);
        made.setCentre(BlockPos.containing(c));
        level.addFreshEntity(made);
        TestEnd.then(helper, () -> level.getEntitiesOfClass(ThrummotherEntity.class, around).forEach(Entity::discard));
        return () -> {
            List<ThrummotherEntity> all = level.getEntitiesOfClass(ThrummotherEntity.class, around);
            helper.assertTrue(all.size() == 1, "expected one Thrummother, found " + all.size());
            return all.get(0);
        };
    }

    private static Vec3 floor(GameTestHelper helper) {
        return Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 1, 1)));
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "thrummother_dance")
    public static void danceLandsWhereItSays(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 c = floor(helper);
        Supplier<ThrummotherEntity> queen = queen(helper, c);
        helper.startSequence()
                .thenExecute(() -> {
                    queen.get().wakeForTest();
                    queen.get().dance().start(level, SPOKE, BUZZES);
                })
                .thenWaitUntil(() -> helper.assertTrue(queen.get().dance().tookTicks() >= 0, "the swarm never landed"))
                .thenExecute(() -> {
                    ThrumDance dance = queen.get().dance();
                    long want = 42 + 8L * BUZZES;
                    helper.assertTrue(dance.tookTicks() == want, "it landed " + dance.tookTicks() + " ticks after the turn, not " + want);
                    Vec3 at = dance.landedAt();
                    helper.assertTrue(ThrumDance.spokeOf(c, at) == SPOKE, "it landed on spoke " + ThrumDance.spokeOf(c, at));
                    double out = Math.hypot(at.x - c.x, at.z - c.z);
                    helper.assertTrue(Math.abs(out - (4.0 * BUZZES - 2.0)) < 0.01, "it landed " + out + " blocks out");
                })
                .thenSucceed();
    }

    /** 4: one spoke in 40 ticks, back again after a pipe's stall, and open where a strike peeled. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "thrummother_curtain")
    public static void curtainTurnsReversesAndPeels(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 c = floor(helper);
        Supplier<ThrummotherEntity> queen = queen(helper, c);
        double[] was = new double[1];
        helper.startSequence()
                .thenExecute(() -> {
                    queen.get().wakeForTest();
                    was[0] = queen.get().curtains().raise(level, 0, 0).angle;
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    double turned = turned(queen.get(), was[0]);
                    helper.assertTrue(Math.abs(turned - 30.0) <= 1.6, "the curtain turned " + turned + " degrees in 40 ticks");
                    was[0] = queen.get().curtains().all().get(0).angle;
                    queen.get().curtains().reverse();
                })
                .thenIdle(ThrumCurtains.STALL + 40)
                .thenExecute(() -> {
                    double turned = turned(queen.get(), was[0]);
                    helper.assertTrue(Math.abs(turned + 30.0) <= 1.6, "after the pipe it turned " + turned + ", not back 30");
                    ThrumCurtains curtains = queen.get().curtains();
                    Vec3 band4 = c.add(ThrumDance.alongDegrees(curtains.all().get(0).angle).scale(14.0)).add(0, 1, 0);
                    helper.assertTrue(curtains.solidAt(band4), "no bees in band 4 on the curtain's arm");
                    curtains.peel(4);
                    helper.assertFalse(curtains.solidAt(band4), "a strike's peel left band 4 shut");
                })
                .thenSucceed();
    }

    private static double turned(ThrummotherEntity queen, double from) {
        return net.minecraft.util.Mth.wrapDegrees(queen.curtains().all().get(0).angle - from);
    }

    /** 8, Dissonant: through the Swarming to the Cluster at 25%, two curtains opposite, honey in bands 3 and 4. */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "thrummother_cluster")
    public static void dissonantClusterStandsTwoCurtains(GameTestHelper helper) {
        Supplier<ThrummotherEntity> queen = queen(helper, floor(helper));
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
                    List<ThrumCurtains.Curtain> two = queen.get().curtains().all();
                    double apart = Math.abs(net.minecraft.util.Mth.wrapDegrees(two.get(0).angle - two.get(1).angle));
                    helper.assertTrue(Math.abs(apart - 180.0) <= 1.0, "the curtains stand " + apart + " degrees apart");
                    helper.assertTrue(two.get(0).dir == two.get(1).dir, "the curtains turn different ways");
                    ThrumFlood flood = queen.get().flood();
                    for (int s = 0; s < ThrumDance.SPOKES; s++) {
                        helper.assertTrue(flood.flooded(4, s) && flood.flooded(3, s), "spoke " + s + " is dry");
                    }
                })
                .thenSucceed();
    }

    /** 8, Hollow: two clockwise exits, and her next dance at that player aims a spoke clockwise; the lean is spent. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "thrummother_hollow")
    public static void hollowDancesWhereYouDodged(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 c = floor(helper);
        Supplier<ThrummotherEntity> queen = queen(helper, c);
        TestPlayer dodger = TestPlayers.spawn(helper, c.add(ThrumDance.along(4).scale(6.0)), "thrum_dodger");
        helper.startSequence()
                .thenExecute(() -> {
                    ThrummotherEntity q = queen.get();
                    q.wakeForTest();
                    q.resonanceForTest(Resonance.Mode.HOLLOW);
                    q.habits().exit(dodger.getUUID(), 1);
                    q.habits().exit(dodger.getUUID(), 1);
                    helper.assertTrue(q.dance().at(level, dodger), "no spoke was clear to dance at");
                    helper.assertTrue(q.dance().spoke() == 5, "she danced spoke " + q.dance().spoke() + ", not 5");
                    helper.assertTrue(q.dance().buzzes() == 2, "she danced " + q.dance().buzzes() + " buzzes, not 2");
                    helper.assertTrue(q.habits().lean(dodger.getUUID()) == 0, "the lean was not spent");
                })
                .thenSucceed();
    }

    /** 9: a second hit of 20% or more inside 20 ticks is held back; after them it lands. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "thrummother_grace")
    public static void noTwoBigHitsInTwentyTicks(GameTestHelper helper) {
        Vec3 c = floor(helper);
        Supplier<ThrummotherEntity> queen = queen(helper, c);
        TestPlayer victim = TestPlayers.spawn(helper, c.add(4.0, 0.0, 0.0), "thrum_victim");
        helper.startSequence()
                .thenExecute(() -> {
                    queen.get().wakeForTest();
                    queen.get().strike(victim, ThrumDance.LAND, Vec3.ZERO, 0.0);
                    helper.assertTrue(victim.hits.size() == 1, "the first strike did not land");
                    helper.assertFalse(queen.get().strike(victim, ThrumDance.LAND, Vec3.ZERO, 0.0),
                            "a second big strike landed at once");
                    helper.assertTrue(victim.hits.size() == 1, "a second big strike reached the player at once");
                })
                .thenIdle(ThrummotherEntity.BIG_GRACE + 1)
                .thenExecute(() -> {
                    queen.get().strike(victim, ThrumDance.LAND, Vec3.ZERO, 0.0);
                    helper.assertTrue(victim.hits.size() >= 2, "a big strike after the grace never reached the player");
                })
                .thenSucceed();
    }
}
