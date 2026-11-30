package com.cybersicilian.exile_core.compat.irons;

import static com.cybersicilian.exile_core.skills.SkillsGameTest.gains;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import io.redspace.ironsspellbooks.api.events.SpellHealEvent;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * An Iron's heal on another player trains Warding (#915). Registered only by {@code IronsResonance}, when Iron's is
 * loaded: no {@code @GameTestHolder}, because NeoForge loads every holder class and this one can't verify without
 * Iron's (it crashed every non-magic GameTest run, #1103).
 */
@PrefixGameTestTemplate(false)
public final class WardingHealGameTest {
    private WardingHealGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void healingAnotherPlayerTrainsWarding(GameTestHelper helper) {
        var ally = MockPlayers.join(helper, "sk_patient");
        gains(helper, "sk_healer", Skill.WARDING, 1, p -> {
            NeoForge.EVENT_BUS.post(new SpellHealEvent(p, ally, 8f, null));
            MockPlayers.leave(ally);
        });
    }
}
