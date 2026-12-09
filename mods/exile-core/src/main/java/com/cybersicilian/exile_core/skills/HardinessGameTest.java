package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.SkillsGameTest.gains;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.resist.Resist;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheTicks;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Resilience, the affinities, Jumping, Sprinting and Recovery (docs/progression/skills-niche-9.md). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HardinessGameTest {
    private HardinessGameTest() {}

    private static Skill skill(String id) { return Skill.require(id); }

    /** Every harm has a skill with a table, a bonus of its own and a row that trains it. */
    @GameTest(template = "empty")
    public static void everyHarmHasAnAffinity(GameTestHelper helper) {
        for (Resist r : Resist.values()) {
            Affinities.Affinity a = Affinities.OF.get(r);
            if (a == null) { helper.fail(r + " has no affinity"); return; }
            if (SkillTable.def(skill(a.skill())).isEmpty() || SkillTable.at99(a.stat()) <= 0) { helper.fail(a + " has no table or bonus"); return; }
            var row = ActXpTable.of(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "endure_" + r.id()), null);
            if (row == null || row.skill() != skill(a.skill())) { helper.fail("endure_" + r.id() + " trains " + row); return; }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void harmTrainsResilience(GameTestHelper helper) {
        gains(helper, "h_harm", skill(Hardiness.RESILIENCE), 80, p -> p.hurt(p.damageSources().generic(), 2));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void fireTrainsEmberskin(GameTestHelper helper) {
        gains(helper, "h_fire", skill("emberskin"), 80, p -> p.hurt(p.damageSources().onFire(), 2));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void healingTrainsRecovery(GameTestHelper helper) {
        gains(helper, "h_heal", skill(Hardiness.RECOVERY), 1, p -> {
            for (int i = 0; i < 6; i++) {
                p.setHealth(4);
                p.heal(4);
            }
        });
    }

    @GameTest(template = "empty")
    public static void longJumpsTrainJumping(GameTestHelper helper) {
        gains(helper, "h_jump", skill(Footing.JUMPING), 1, p -> {
            for (int i = 0; i < Footing.JUMPS_PAID; i++) Footing.landed(p, p.position().add(Footing.CLEARS + 1, 0, 0));
        });
    }

    @GameTest(template = "empty")
    public static void runningTrainsSprinting(GameTestHelper helper) {
        gains(helper, "h_sprint", skill(Footing.SPRINTING), 1, p -> {
            NicheTicks.second(p);
            for (int i = 0; i < 2; i++) {
                p.setSprinting(true);
                p.setPos(p.position().add(0, 0, 30));
                NicheTicks.second(p);
            }
        });
    }

    /** At 99 the world's fire does nothing, and the bonus takes its share of the rest. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void fireCannotHurtASalamander(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "h_salamander");
        ExileXp.of(p).progress().restoreXp(skill("emberskin"), XpCurve.xpForLevel(XpCurve.MAX_LEVEL));
        helper.runAfterDelay(80, () -> {
            double share = Affinities.share(p, Resist.FIRE);
            float before = p.getHealth();
            p.hurt(p.damageSources().lava(), 4);
            float after = p.getHealth();
            MockPlayers.leave(p);
            if (Math.abs(share - 0.55) > 0.01)   // emberskin.fire_harm at99 0.45
            helper.fail("a share of " + share + " of fire lands at 99");
            else if (after < before) helper.fail("lava hurt: " + before + " -> " + after);
            else helper.succeed();
        });
    }
}
