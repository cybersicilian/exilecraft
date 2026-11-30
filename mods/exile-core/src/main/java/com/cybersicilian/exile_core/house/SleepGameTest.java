package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.XpMultiplier;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The home bonus counts only while rested: two missed nights drop it to x1.0, a night at home restores it (#854). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SleepGameTest {
    private SleepGameTest() {}

    @GameTest(template = "empty")
    public static void missedNightsDropTheHomeBonus(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper, "sleeper");
        try {
            PlayerData d = ExileXp.of(player);
            long today = Sleep.today(player);
            d.setHouseScore(40);
            helper.assertTrue(d.rested(), "a player seen for the first time is rested");
            double full = d.homeMultiplier();
            helper.assertTrue(full > XpMultiplier.NEUTRAL, "a scored home lifts the multiplier: " + full);
            d.refreshRest(today + 1);
            helper.assertTrue(d.homeMultiplier() == full, "one missed night keeps it");
            d.refreshRest(today + 2);
            helper.assertTrue(d.homeMultiplier() == XpMultiplier.NEUTRAL, "two missed nights: x1.0, " + d.homeMultiplier());
            helper.assertFalse(d.rested(), "unrested");
            d.restOn(today + 2);
            helper.assertTrue(d.homeMultiplier() == full, "a night slept at home restores it");
            helper.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }
}
