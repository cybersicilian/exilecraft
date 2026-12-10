package com.cybersicilian.exile.compat.afflictions;

import com.cybersicilian.exile.compat.CompatPatch;
import com.cybersicilian.exile.compat.ExileCompat;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Werewolves' turn and Vampirism's sun burn follow the sun over where they stand (#3057). Without Werewolves and Exile
 * Core this passes as skipped and the body ({@link LocalNightChecks}, which names Exile Core's sky) never loads.
 */
@GameTestHolder(ExileCompat.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LocalNightGameTest {
    private LocalNightGameTest() {}

    @GameTest(template = "empty")
    public static void theAfflictionsKeepTheLocalNight(GameTestHelper helper) {
        if (CompatPatch.WEREWOLVES_LOCAL_NIGHT.active()) LocalNightChecks.twoLongitudes(helper);
        else helper.succeed();
    }
}
