package com.cybersicilian.exile.compat.monsterexpansion;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.adrenaline.Adrenaline;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.stamina.Stamina;
import com.cybersicilian.exile_core.skills.SkillsGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.common.NeoForge;
import net.saksolm.monsterexpansion.api.PlayerRollEvent;
import net.saksolm.monsterexpansion.event.RollEventsServer;

/** The bodies of {@link OneDodgeGameTest}; they name Monster Expansion's and Exile Core's classes. */
final class OneDodgeChecks {
    /** Upstream's roll: speed 1, three invulnerable ticks, half a point of exhaustion. */
    private static final double SPEED = 1.0;
    private static final int IFRAMES = 3;
    private static final float EXHAUSTION = 0.5F;

    private OneDodgeChecks() {}

    private static PlayerRollEvent.Start roll(ServerPlayer p) {
        return NeoForge.EVENT_BUS.post(new PlayerRollEvent.Start(p, SPEED, IFRAMES, EXHAUSTION));
    }

    static void aFullMeterBurstsTheRollAndEmpties(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "od_burst");
        GameRules.BooleanValue rule = helper.getLevel().getGameRules().getRule(Adrenaline.RULE);
        boolean was = rule.get();
        rule.set(true, helper.getLevel().getServer());
        try {
            helper.assertTrue(Math.abs(roll(p).speed() - SPEED) < 1e-6, "an empty meter leaves the roll as it is");
            Adrenaline.fill(p);
            PlayerRollEvent.Start burst = roll(p);
            helper.assertTrue(Math.abs(burst.speed() - SPEED * OneDodge.BURST_SPEED) < 1e-6,
                    "a full meter makes the roll go further (speed " + burst.speed() + ")");
            helper.assertTrue(burst.iframeTicks() >= Adrenaline.BURST_TICKS,
                    "a burst roll is untouchable for " + Adrenaline.BURST_TICKS + " ticks (got " + burst.iframeTicks() + ")");
            helper.assertTrue(Adrenaline.level(p) == 0.0F, "the burst emptied the meter (" + Adrenaline.level(p) + ")");
            helper.assertTrue(Math.abs(roll(p).speed() - SPEED) < 1e-6, "the roll after a burst is plain again");
        } finally {
            rule.set(was, helper.getLevel().getServer());
            MockPlayers.leave(p);
        }
        helper.succeed();
    }

    /** Runs {@code body} with a game rule on, then puts the rule back. */
    private static void with(GameTestHelper helper, GameRules.Key<GameRules.BooleanValue> key, Runnable body) {
        GameRules.BooleanValue rule = helper.getLevel().getGameRules().getRule(key);
        boolean was = rule.get();
        rule.set(true, helper.getLevel().getServer());
        try {
            body.run();
        } finally {
            rule.set(was, helper.getLevel().getServer());
        }
    }

    /** #325: a roll costs Core stamina, not food; an empty bar refuses it before the Adrenaline burst is spent. */
    static void aRollCostsStaminaAndAnEmptyBarRefusesIt(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "od_stamina");
        try {
            with(helper, Stamina.RULE, () -> with(helper, Adrenaline.RULE, () -> {
                Stamina.refill(p);
                float before = Stamina.get(p);
                PlayerRollEvent.Start paid = roll(p);
                float spent = before - Stamina.get(p);
                helper.assertTrue(!paid.isCanceled(), "a rested Agility 1 player can roll");
                helper.assertTrue(paid.exhaustion() == 0.0F, "the roll costs no food (" + paid.exhaustion() + ")");
                Stamina.refill(p);
                float discount = (float) com.cybersicilian.exile_core.skills.ExileSkills.bonus(p, "dodging.stamina_dodge");
                Stamina.spend(p, Stamina.ROLL_COST * (1 - discount));
                float reference = before - Stamina.get(p);
                helper.assertTrue(spent > 0.0F && Math.abs(spent - reference) < 1e-3F,
                        "a base roll charges exactly one stamina debit (spent " + spent + ", expected " + reference + ")");

                Stamina.spend(p, Stamina.max(p) * 10);
                helper.assertTrue(Stamina.get(p) == 0.0F, "the bar is drained");
                Adrenaline.fill(p);
                helper.assertTrue(roll(p).isCanceled(), "an empty bar refuses the roll");
                helper.assertTrue(Adrenaline.level(p) > 0.0F, "a refused roll keeps the Adrenaline burst");
            }));
        } finally {
            MockPlayers.leave(p);
        }
        helper.succeed();
    }

    static void tauntNeedsTwoUnbrokenMisses(GameTestHelper h) {
        var foe = h.spawn(EntityType.ZOMBIE, new BlockPos(1,2,1));
        var target = h.spawn(EntityType.COW, new BlockPos(2,2,1));
        var one = java.util.UUID.randomUUID();
        var two = java.util.UUID.randomUUID();
        h.assertTrue(!DodgePerks.secondMiss(foe,one,10), "first miss");
        h.assertTrue(!DodgePerks.secondMiss(foe,one,10), "same impact twice");
        h.assertTrue(!DodgePerks.secondMiss(foe,two,20), "different dodger");
        h.assertTrue(!DodgePerks.secondMiss(foe,two,121), "more than five seconds");
        h.assertTrue(target.hurt(h.getLevel().damageSources().mobAttack(foe),2), "control blow landed");
        h.assertTrue(!DodgePerks.secondMiss(foe,two,126), "landed hit broke streak");
        h.assertTrue(DodgePerks.secondMiss(foe,two,226), "two consecutive misses at five seconds");
        h.assertTrue(!DodgePerks.secondMiss(foe,two,230), "stagger spent the streak");
        h.succeed();
    }

    static void aRollThatEvadesAHitTrainsDodging(GameTestHelper helper) {
        Zombie foe = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        foe.setNoAi(true);
        SkillsGameTest.gains(helper, "od_evade", Skill.require("dodging"), 1, p -> {
            var xp = ExileXp.of(p);
            var dodging = Skill.require("dodging");
            long before = xp.xp(dodging);
            NeoForge.EVENT_BUS.post(new PlayerRollEvent.Evaded(p, helper.getLevel().damageSources().fall()));
            helper.assertTrue(xp.xp(dodging) == before, "a landing does not train Dodging");
            RollEventsServer.startIframes(p, IFRAMES);
            p.hurt(helper.getLevel().damageSources().mobAttack(foe), 2.0F);
            long paid = xp.xp(dodging);
            helper.assertTrue(paid > before, "the first evasion paid");
            NeoForge.EVENT_BUS.post(new PlayerRollEvent.Evaded(p, helper.getLevel().damageSources().mobAttack(foe)));
            helper.assertTrue(xp.xp(dodging) == paid, "one dodge pays once");
        });
    }
}
