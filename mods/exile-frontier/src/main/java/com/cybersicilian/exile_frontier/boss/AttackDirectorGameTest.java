package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.combat.PartyScaling;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #892: a four-player fight scales the boss to 3.25 times its health, and its director lets at most two tells fly at
 * once, spaces two landings on one player and gives a player grace after a big hit.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AttackDirectorGameTest {
    private AttackDirectorGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "attack_director")
    public static void fourPlayersScaleAndTellsAreCapped(GameTestHelper helper) {
        // Its ground ticks first: the 1-block template forces only its own chunk, and a boss a block past it never
        // scaled (#1747, #530). The delay counts from then.
        Arena.whenLoaded(helper, new BlockPos(-1, 0, -1), new BlockPos(4, 0, 4), () -> scaleAndCap(helper));
    }

    private static void scaleAndCap(GameTestHelper helper) {
        List<TestPlayer> players = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            players.add(TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(i, 2, 3))),
                    "director_" + i));
        }
        GaleOrreryEntity boss = helper.spawn(FrontierRegistries.GALE_ORRERY.get(), new BlockPos(1, 2, 1));
        helper.runAfterDelay(25, () -> {
            // The factor itself; HealthCeilingGameTest checks the 1560 health it gives past vanilla's 1024 (#1020).
            AttributeModifier party = boss.getAttribute(Attributes.MAX_HEALTH).getModifier(PartyScaling.MODIFIER);
            double factor = party == null ? 1.0 : 1.0 + party.amount();
            helper.assertTrue(Math.abs(factor - 3.25) < 1.0E-6, "four players scaled the boss by " + factor);
            helper.assertTrue(boss.getHealth() == boss.getMaxHealth(), "scaling lost the boss's share of health");

            AttackDirector director = new AttackDirector();
            long now = 1000L;
            UUID a = players.get(0).getUUID();
            UUID b = players.get(1).getUUID();
            helper.assertTrue(director.admit(a, now, 30), "the first tell was refused");
            helper.assertTrue(!director.admit(a, now + 2, 30), "a second landing on one player within the spacing");
            helper.assertTrue(director.admit(null, now, 20), "an arena tell was refused with one in flight");
            helper.assertTrue(!director.admit(b, now, 40), "a third tell flew while two were in flight");
            helper.assertTrue(director.inFlight(now) == AttackDirector.CAP, "expected two tells in flight");
            helper.assertTrue(director.inFlight(now + 30) == 0, "landed tells still count as in flight");

            TestPlayer hit = players.get(2);
            director.hitTaken(hit, hit.getMaxHealth() * AttackDirector.BIG_HIT, now);
            helper.assertTrue(!director.admit(hit.getUUID(), now + 1, 20), "a tell picked a player in grace");
            helper.assertTrue(director.admit(hit.getUUID(), now + AttackDirector.GRACE, 20), "grace never ended");

            boss.discard();
            players.forEach(TestPlayers::remove);
            helper.succeed();
        });
    }

    /**
     * #2162: a hit-stop holds the boss's wind-ups, and its director's landings with them, so a blow held by the stop
     * still counts as in flight, and a second blow on that player can't land within the spacing of it.
     */
    @GameTest(template = "empty", timeoutTicks = 60, batch = "attack_director")
    public static void aStopKeepsTheSpacing(GameTestHelper helper) {
        GaleOrreryEntity boss = helper.spawn(FrontierRegistries.GALE_ORRERY.get(), new BlockPos(1, 2, 1));
        AttackDirector director = boss.director();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        long start = helper.getLevel().getGameTime();
        helper.assertTrue(director.admit(a, start, 10), "the first tell was refused");
        BossImpact.hitStop(boss, null, 5); // it now lands at start + 15
        helper.runAfterDelay(11, () -> {
            long now = helper.getLevel().getGameTime();
            helper.assertTrue(director.inFlight(now) == 1, "a blow held by the stop counted as landed");
            helper.assertTrue(!director.admit(a, now, 7), "a second landing within the spacing of a held blow");
            helper.assertTrue(director.admit(b, now, 7), "another player's tell was refused");
            boss.discard();
            helper.succeed();
        });
    }
}
