package com.cybersicilian.exile_core.compat.resonance;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ExileCompat;
import com.cybersicilian.exile_core.compat.ars.SourceJarChecks;
import com.cybersicilian.exile_core.compat.botania.ResonancePoolChecks;
import com.cybersicilian.exile_core.compat.vitae.AltarChecks;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Liquid Resonance faces on mana pools, Source jars and the altar (#384). The magic mods, Create and CEI are in
 * Core's dev run only with {@code -PwithMagic}; without them these pass as skipped, and each mod's bodies (which name
 * its classes) are never loaded.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ResonanceFaceGameTest {
    private ResonanceFaceGameTest() {}

    /** True (and the test passes) when {@code mod}, Create or CEI is missing. */
    private static boolean skipped(GameTestHelper helper, String mod) {
        ModList mods = ModList.get();
        if (mods.isLoaded(mod) && mods.isLoaded(LiquidResonance.MOD) && mods.isLoaded(ExileCompat.CREATE)) return false;
        helper.succeed();
        return true;
    }

    @GameTest(template = "empty")
    public static void createTankPumpsIntoAPoolAndBack(GameTestHelper helper) {
        if (!skipped(helper, ExileCompat.BOTANIA)) ResonancePoolChecks.createTankPumpsIntoAPoolAndBack(helper);
    }

    @GameTest(template = "empty")
    public static void onlyWholeMbLeaveAPool(GameTestHelper helper) {
        if (!skipped(helper, ExileCompat.BOTANIA)) ResonancePoolChecks.onlyWholeMbLeaveAPool(helper);
    }

    @GameTest(template = "empty")
    public static void aFullPoolRefusesTheRest(GameTestHelper helper) {
        if (!skipped(helper, ExileCompat.BOTANIA)) ResonancePoolChecks.aFullPoolRefusesTheRest(helper);
    }

    @GameTest(template = "empty")
    public static void creativePoolHasNoFace(GameTestHelper helper) {
        if (!skipped(helper, ExileCompat.BOTANIA)) ResonancePoolChecks.creativePoolHasNoFace(helper);
    }

    @GameTest(template = "empty")
    public static void createTankPumpsIntoAJarAndBack(GameTestHelper helper) {
        if (!skipped(helper, ExileCompat.ARS)) SourceJarChecks.createTankPumpsIntoAJarAndBack(helper);
    }

    @GameTest(template = "empty")
    public static void aFullJarRefusesTheRest(GameTestHelper helper) {
        if (!skipped(helper, ExileCompat.ARS)) SourceJarChecks.aFullJarRefusesTheRest(helper);
    }

    @GameTest(template = "empty")
    public static void creativeJarHasNoFace(GameTestHelper helper) {
        if (!skipped(helper, ExileCompat.ARS)) SourceJarChecks.creativeJarHasNoFace(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void createTankPumpsIntoTheAltarAndBack(GameTestHelper helper) {
        if (!skipped(helper, ExileCompat.VITAE)) AltarChecks.createTankPumpsIntoTheAltarAndBack(helper);
    }

    @GameTest(template = "empty")
    public static void essentiaVitaeStillGoesIn(GameTestHelper helper) {
        if (!skipped(helper, ExileCompat.VITAE)) AltarChecks.essentiaVitaeStillGoesIn(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void rejectedOffersCannotKeepABurnerFull(GameTestHelper helper) {
        if (!ModList.get().isLoaded("createarscompact")) helper.succeed();
        else SourceJarChecks.rejectedOffersCannotKeepABurnerFull(helper);
    }
}
