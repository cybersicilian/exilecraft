package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ars.ArsSpellcraftChecks;
import com.cybersicilian.exile_core.compat.irons.IronsSpellcraftChecks;
import com.cybersicilian.exile_core.compat.vitae.SigilConcentrationChecks;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Spellcraft in the world (#528): the one bar and scaling, concentration, dual-cast and fallen stars. Iron's is in
 * Core's dev run always; Ars Nouveau and Neo Vitae only with {@code -PwithMagic}. A test whose mods are missing passes
 * as skipped, and the bodies (which name each mod's classes) are never loaded.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SpellcraftGameTest {
    private SpellcraftGameTest() {}

    private static final String IRONS = "irons_spellbooks", ARS = "ars_nouveau", VITAE = "neovitae";

    /** True (and the test passes) when any of {@code mods} is missing. */
    private static boolean skipped(GameTestHelper helper, String... mods) {
        for (String m : mods) {
            if (!ModList.get().isLoaded(m)) {
                helper.succeed();
                return true;
            }
        }
        return false;
    }

    @GameTest(template = "empty")
    public static void ironsDualCastSpendsTwiceForOneLevelMore(GameTestHelper helper) {
        if (!skipped(helper, IRONS)) IronsSpellcraftChecks.dualCastSpendsTwiceForOneLevelMore(helper);
    }

    @GameTest(template = "empty")
    public static void aSecondSelfBuffEndsTheFirst(GameTestHelper helper) {
        if (!skipped(helper, IRONS)) IronsSpellcraftChecks.aSecondSelfBuffEndsTheFirst(helper);
    }

    @GameTest(template = "empty")
    public static void aFallenStarRefillsTheBar(GameTestHelper helper) {
        if (!skipped(helper, IRONS)) IronsSpellcraftChecks.aFallenStarRefillsTheBar(helper);
    }

    @GameTest(template = "empty")
    public static void arsDrawsOnTheOneBar(GameTestHelper helper) {
        if (!skipped(helper, IRONS, ARS)) ArsSpellcraftChecks.arsDrawsOnTheOneBar(helper);
    }

    @GameTest(template = "empty")
    public static void arsDamageScalesWithSchoolPower(GameTestHelper helper) {
        if (!skipped(helper, IRONS, ARS)) ArsSpellcraftChecks.arsDamageScalesWithSchoolPower(helper);
    }

    @GameTest(template = "empty")
    public static void arsDualCastCostsTwice(GameTestHelper helper) {
        if (!skipped(helper, IRONS, ARS)) ArsSpellcraftChecks.arsDualCastCostsTwice(helper);
    }

    @GameTest(template = "empty")
    public static void aSecondSigilEndsTheFirst(GameTestHelper helper) {
        if (!skipped(helper, VITAE)) SigilConcentrationChecks.aSecondSigilEndsTheFirst(helper);
    }
}
