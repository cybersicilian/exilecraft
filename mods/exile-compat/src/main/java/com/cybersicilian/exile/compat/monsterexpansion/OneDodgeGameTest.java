package com.cybersicilian.exile.compat.monsterexpansion;

import com.cybersicilian.exile.compat.CompatPatch;
import com.cybersicilian.exile.compat.ExileCompat;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The one dodge (#1474): a full Adrenaline meter bursts the next roll and empties, a hit a roll evades trains
 * Dodging, and a roll costs Core stamina and is refused on an empty bar (#325). Run with {@code ./gradlew :exile-compat:runGameTestServer -PwithMonsterExpansion}; without Monster Expansion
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
    public static void tauntNeedsTwoUnbrokenMisses(GameTestHelper helper) {
        if (!skipped(helper)) OneDodgeChecks.tauntNeedsTwoUnbrokenMisses(helper);
    }

    @GameTest(template = "empty")
    public static void aRollThatEvadesAHitTrainsDodging(GameTestHelper helper) {
        if (!skipped(helper)) OneDodgeChecks.aRollThatEvadesAHitTrainsDodging(helper);
    }

    @GameTest(template = "empty")
    public static void aRollCostsStaminaAndAnEmptyBarRefusesIt(GameTestHelper helper) {
        if (!skipped(helper)) OneDodgeChecks.aRollCostsStaminaAndAnEmptyBarRefusesIt(helper);
    }
}
