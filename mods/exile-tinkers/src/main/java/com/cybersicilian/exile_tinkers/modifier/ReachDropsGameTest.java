package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The three Reach bosses' Dissonant-only drops (#3459): Lockspring holds only a hit over two fifths and lands half of
 * it, the Gaff pulls only a foe that is leaving, and Return Stroke gives back no more than a fifth of the wearer's
 * health. The rules, as numbers; what they do in a fight is the play check's.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ReachDropsGameTest {
    private ReachDropsGameTest() {
    }

    @GameTest(template = "empty")
    public static void theThreeDropsKeepTheirRules(GameTestHelper helper) {
        helper.assertTrue(!LockspringModifier.holds(8.0F, 20.0F) && LockspringModifier.holds(8.1F, 20.0F),
                "Lockspring does not hold from just over two fifths");
        helper.assertTrue(LockspringModifier.lands(12.0F) == 6.0F, "a held hit does not land at half");
        helper.assertTrue(LockspringModifier.EVERY == 1200 && LockspringModifier.HOLD == 40, "Lockspring is not 40 ticks a minute");

        // The wielder stands 3 blocks east of the target (dx = +3).
        helper.assertTrue(GaffModifier.leaves(3.0, 0.0, -0.2, 0.0), "a foe walking west, away, is not leaving");
        helper.assertTrue(!GaffModifier.leaves(3.0, 0.0, 0.2, 0.0), "a foe coming on is pulled");
        helper.assertTrue(!GaffModifier.leaves(3.0, 0.0, 0.0, 0.0), "a foe standing still is pulled");
        helper.assertTrue(!GaffModifier.leaves(3.0, 0.0, 0.0, 0.3), "a foe crossing in front is pulled");

        helper.assertTrue(ReturnStrokeModifier.returned(3.0F, 20.0F) == 3.0F, "a small shock is not handed on whole");
        helper.assertTrue(ReturnStrokeModifier.returned(9.0F, 20.0F) == 4.0F, "a large shock is not capped at a fifth of health");
        helper.assertTrue(ReturnStrokeModifier.WINDOW == 60, "the stroke is not kept 60 ticks");
        helper.succeed();
    }
}
