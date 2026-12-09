package com.cybersicilian.exile_core.compat.movement;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.gametest.framework.GameTest;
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
