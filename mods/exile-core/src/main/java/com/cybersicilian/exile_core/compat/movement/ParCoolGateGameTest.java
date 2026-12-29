package com.cybersicilian.exile_core.compat.movement;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.Landing;
import net.minecraft.gametest.framework.GameTest;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * ParCool's actions open by Agility (#933): at level 1 a player can break a fall but not wall-run; at 20 they can
 * wall-run but not slide. Moves train Agility once per cooldown ({@link ParCoolTraining}, #1377). The checks read only
 * Exile's own types, so they run without ParCool: a GameTest mock player crashes the server with ParCool loaded (see
 * the -PwithMovement note in build.gradle).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ParCoolGateGameTest {
    private ParCoolGateGameTest() {}

    @GameTest(template = "empty")
    public static void parcoolActionsOpenByAgility(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "pc_gate");
        try {
            helper.assertTrue(ParCoolGate.allows(p, "breakfall"), "breakfall is open at Agility 1");
            helper.assertTrue(!ParCoolGate.allows(p, "wall_run"), "wall run is shut at Agility 1");
            ExileXp.of(p).progress().addXp(Skill.AGILITY, XpCurve.xpForLevel(20));
            helper.assertTrue(ParCoolGate.allows(p, "wall_run"), "wall run opens at Agility 20");
            helper.assertTrue(!ParCoolGate.allows(p, "slide"), "slide waits for Agility 30");
            helper.assertTrue(!ParCoolGate.allows(p, "vault"), "vaulting waits for the Vault perk, not a level (#98)");
            ExileXp.of(p).progress().restorePerk("agility.vault");
            helper.assertTrue(ParCoolGate.allows(p, "vault"), "the Vault perk opens ParCool's vault");
        } finally {
            MockPlayers.leave(p);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aLandingTrainsOnce(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "pc_landing");
        try {
            var xp = ExileXp.of(p);
            xp.progress().restorePerk("agility.breakfall");
            p.setShiftKeyDown(true);
            Skill falling = Skill.require("falling");
            long before = xp.xp(Skill.AGILITY);
            long fallBefore = xp.xp(falling);
            helper.assertTrue(ParCoolTraining.started(p, Landing.TIMED) == 0, "no credit for a start packet alone");
            Landing.timed(p);
            var timed = new LivingFallEvent(p, 7, 0.2f);
            timed.setCanceled(true);
            NeoForge.EVENT_BUS.post(timed);
            long paid = xp.xp(Skill.AGILITY);
            helper.assertTrue(paid > before && timed.getDamageMultiplier() == 0.2f, "one timed landing");
            var roll = NeoForge.EVENT_BUS.post(new LivingFallEvent(p, 7, 1));
            helper.assertTrue(roll.getDamageMultiplier() == 0.5f, "roll still works inside the XP cooldown");
            helper.assertTrue(xp.xp(Skill.AGILITY) == paid && xp.xp(falling) == fallBefore, "no extra XP");
            xp.progress().restorePerk("falling.tuck");
            var tuck = NeoForge.EVENT_BUS.post(new LivingFallEvent(p, 7, 1));
            helper.assertTrue(tuck.getDamageMultiplier() == 0.6f, "stationary tuck only");
            helper.assertTrue(xp.xp(falling) > fallBefore, "tuck trains Falling");
        } finally {
            MockPlayers.leave(p);
        }
        helper.succeed();
    }

    /** ParCool's moves train Agility (#1377): a wall run pays its row once per cooldown; a crawl has no row. */
    @GameTest(template = "empty")
    public static void parcoolMovesTrainAgility(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "pc_train");
        try {
            ResourceLocation wallRun = ResourceLocation.fromNamespaceAndPath("parcool", "wall_run");
            helper.assertTrue(ParCoolTraining.started(p, wallRun) > 0, "a wall run pays Agility");
            helper.assertTrue(ParCoolTraining.started(p, wallRun) == 0, "a second wall run inside the cooldown pays nothing");
            helper.assertTrue(ParCoolTraining.started(p, ResourceLocation.fromNamespaceAndPath("parcool", "crawl")) == 0,
                    "crawling pays nothing");
        } finally {
            MockPlayers.leave(p);
        }
        helper.succeed();
    }
}
