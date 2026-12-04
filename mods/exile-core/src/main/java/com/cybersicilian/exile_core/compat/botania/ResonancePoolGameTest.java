package com.cybersicilian.exile_core.compat.botania;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ExileCompat;
import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Mana pools' Liquid Resonance face (#384). Botania, Create and CEI are in Core's dev run only with
 * {@code -PwithBotania}; without them these pass as skipped, and the bodies ({@link ResonancePoolChecks}, which name
 * Botania's classes) are never loaded.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ResonancePoolGameTest {
    private ResonancePoolGameTest() {}

    private static boolean skipped(GameTestHelper helper) {
        ModList mods = ModList.get();
        if (mods.isLoaded(ExileCompat.BOTANIA) && mods.isLoaded(LiquidResonance.MOD) && mods.isLoaded(ExileCompat.CREATE)) {
            return false;
        }
        helper.succeed();
        return true;
    }

    @GameTest(template = "empty")
    public static void createTankPumpsIntoAPoolAndBack(GameTestHelper helper) {
        if (!skipped(helper)) ResonancePoolChecks.createTankPumpsIntoAPoolAndBack(helper);
    }

    @GameTest(template = "empty")
    public static void onlyWholeMbLeaveAPool(GameTestHelper helper) {
        if (!skipped(helper)) ResonancePoolChecks.onlyWholeMbLeaveAPool(helper);
    }

    @GameTest(template = "empty")
    public static void aFullPoolRefusesTheRest(GameTestHelper helper) {
        if (!skipped(helper)) ResonancePoolChecks.aFullPoolRefusesTheRest(helper);
    }

    @GameTest(template = "empty")
    public static void creativePoolHasNoFace(GameTestHelper helper) {
        if (!skipped(helper)) ResonancePoolChecks.creativePoolHasNoFace(helper);
    }
}
