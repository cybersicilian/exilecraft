package com.cybersicilian.exile.compat.monsterexpansion;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.adrenaline.Adrenaline;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.skills.SkillsGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.common.NeoForge;
import net.saksolm.monsterexpansion.api.PlayerRollEvent;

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

    static void aRollThatEvadesAHitTrainsDodging(GameTestHelper helper) {
        Zombie foe = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        foe.setNoAi(true);
        SkillsGameTest.gains(helper, "od_evade", Skill.require("dodging"), 1, p -> NeoForge.EVENT_BUS.post(
                new PlayerRollEvent.Evaded(p, helper.getLevel().damageSources().mobAttack(foe))));
    }
}
