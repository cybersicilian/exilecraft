package com.cybersicilian.exile.compat.monsterexpansion;

import com.cybersicilian.exile.compat.CompatPatch;
import com.cybersicilian.exile.compat.ExileCompat;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The one dodge (#1474): a full Adrenaline meter bursts the next roll and empties, and a hit a roll evades trains
 * Dodging. Run with {@code ./gradlew :exile-compat:runGameTestServer -PwithMonsterExpansion}; without Monster Expansion
 * and Exile Core these pass as skipped and the bodies ({@link OneDodgeChecks}, which name their classes) never load.
 */
@GameTestHolder(ExileCompat.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OneDodgeGameTest {
    private OneDodgeGameTest() {}

    private static boolean skipped(GameTestHelper helper) {
        if (CompatPatch.ONE_DODGE.active()) return false;
        helper.succeed();
        return true;
    }

    @GameTest(template = "empty")
    public static void aFullMeterBurstsTheRollAndEmpties(GameTestHelper helper) {
        if (!skipped(helper)) OneDodgeChecks.aFullMeterBurstsTheRollAndEmpties(helper);
    }

    @GameTest(template = "empty")
    public static void aRollThatEvadesAHitTrainsDodging(GameTestHelper helper) {
        if (!skipped(helper)) OneDodgeChecks.aRollThatEvadesAHitTrainsDodging(helper);
    }
}
