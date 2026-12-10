package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Subsume, the Ooze Regent's finisher ({@link OozeFinisher}, #3023), headless: a spent player in its ring is gulped to
 * its middle and counted inside, so their own blow on the nucleus lands, and that blow spits them out alive. Here, not
 * in {@code BossFinisherGameTest}, because the Regent's stand-up and its inside are this package's.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OozeFinisherGameTest {
    private OozeFinisherGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "ooze_subsume")
    public static void subsumeHoldsTheSpentAndANucleusBlowSpitsThemOut(GameTestHelper helper) {
        OozeRegentEntity regent = OozeGameTest.standUp(helper, 8);
        TestPlayer[] p = new TestPlayer[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(regent.tickCount > 0, "the Regent hasn't ticked"))
                .thenExecute(() -> {
                    p[0] = TestPlayers.spawn(helper, regent.position().add(0.0, 0.0, OozeFinisher.RING_FORWARD),
                            "ooze_subsume");
                    p[0].setHealth(p[0].getMaxHealth() * 0.2F);
                })
                .thenWaitUntil(() -> helper.assertTrue(BossFinisher.pinned(p[0]), "the spent player was never gulped"))
                .thenExecute(() -> {
                    helper.assertTrue(regent.finisher().busy(), "holding, and not busy");
                    helper.assertTrue(regent.inside().holds(p[0]), "a gulped player isn't counted inside");
                    BossPartEntity<?> nucleus = regent.parts().hitboxes().stream()
                            .filter(b -> OozeRig.NUCLEUS.equals(b.bone())).findFirst().orElse(null);
                    helper.assertTrue(nucleus != null, "no nucleus hitbox");
                    helper.assertTrue(regent.hurtPart(nucleus, regent.damageSources().playerAttack(p[0]),
                            regent.getMaxHealth() * 0.05F), "the held player's blow on the nucleus was refused");
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertFalse(BossFinisher.pinned(p[0]), "struck from inside, and it holds on");
                    helper.assertTrue(p[0].isAlive(), "spat out dead");
                    helper.assertFalse(regent.inside().holds(p[0]), "spat out, still counted inside");
                    helper.assertTrue(p[0].distanceTo(regent) > OozeInside.HALF + 1.0,
                            "not spat out: " + p[0].distanceTo(regent) + " blocks from its middle");
                    TestPlayers.remove(p[0]);
                })
                .thenSucceed();
    }
}
