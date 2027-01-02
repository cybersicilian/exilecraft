package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ars.ArsConditionChecks;
import com.cybersicilian.exile_core.compat.ars.ArsDeckChecks;
import com.cybersicilian.exile_core.compat.ars.ArsSpellcraftChecks;
import com.cybersicilian.exile_core.compat.irons.IronsDeckChecks;
import com.cybersicilian.exile_core.compat.botania.ManaItemChecks;
import com.cybersicilian.exile_core.compat.irons.IronsSpellcraftChecks;
import com.cybersicilian.exile_core.compat.vitae.SigilConcentrationChecks;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Spellcraft in the world (#528): the one bar and scaling, concentration, dual-cast and fallen stars. Iron's is in
 * Core's dev run always; Ars Nouveau, Botania and Neo Vitae only with {@code -PwithMagic}. A test whose mods are missing passes
 * as skipped, and the bodies (which name each mod's classes) are never loaded.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SpellcraftGameTest {
    private SpellcraftGameTest() {}

    private static final String IRONS = "irons_spellbooks", ARS = "ars_nouveau", VITAE = "neovitae", BOTANIA = "botania";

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

    /** Core's shipped reactions file loads into exactly the rules-library table (#551). */
    @GameTest(template = "empty")
    public static void theReactionsFileIsTheDefaultTable(GameTestHelper helper) {
        helper.assertTrue(StainReactions.INSTANCE.table().equals(
                com.cybersicilian.exile.rules.spellcraft.Reactions.DEFAULT), "reactions.json differs from Reactions.DEFAULT");
        helper.succeed();
    }

    /** #551: a sharp hit draws blood (not from a skeleton), and a coated blade's oil smears on. */
    @GameTest(template = "empty")
    public static void woundsBleedAndOilSmears(GameTestHelper helper) {
        var p = SpellcraftTestKit.caster(helper, "spellcraft-wounds");
        var zombie = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 2, 1);
        var skeleton = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.SKELETON, 2, 2, 2);
        zombie.hurt(helper.getLevel().damageSources().playerAttack(p), 4);
        skeleton.hurt(helper.getLevel().damageSources().playerAttack(p), 4);
        helper.assertTrue(Stains.on(zombie).contains(com.cybersicilian.exile.rules.spellcraft.Stain.BLOODY), "a wounded zombie bleeds");
        helper.assertFalse(Stains.on(skeleton).contains(com.cybersicilian.exile.rules.spellcraft.Stain.BLOODY), "a skeleton is bloodless");
        com.cybersicilian.exile_core.alchemy.AlchemyEffects.coatingHit(skeleton,
                new com.cybersicilian.exile_core.alchemy.AlchemyComponents.Coating("none", 1, 1, 1));
        helper.assertTrue(Stains.on(skeleton).contains(com.cybersicilian.exile.rules.spellcraft.Stain.OILED), "a coated blade oils its target");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void ironsHealSkipsACursedTargetAndBloodIsCheap(GameTestHelper helper) {
        if (!skipped(helper, IRONS)) IronsSpellcraftChecks.healSkipsACursedTargetAndBloodIsCheap(helper);
    }

    @GameTest(template = "empty")
    public static void ironsSpentScrollRefillsFromLiquidResonance(GameTestHelper helper) {
        if (!skipped(helper, IRONS, "create_enchantment_industry")) {
            com.cybersicilian.exile_core.compat.irons.IronsDeckChecks.aSpentScrollRefillsFromLiquidResonance(helper);
        }
    }

    @GameTest(template = "empty")
    public static void ironsFireScrollWontBindBeforeItsAct(GameTestHelper helper) {
        if (!skipped(helper, IRONS)) IronsSpellcraftChecks.aFireScrollWontBindBeforeItsAct(helper);
    }

    @GameTest(template = "empty")
    public static void ironsDualCastSpendsTwiceForOneLevelMore(GameTestHelper helper) {
        if (!skipped(helper, IRONS)) IronsSpellcraftChecks.dualCastSpendsTwiceForOneLevelMore(helper);
    }

    @GameTest(template = "empty")
    public static void ironsSpellsReadTheirOwnSchool(GameTestHelper helper) {
        if (!skipped(helper, IRONS)) IronsSpellcraftChecks.spellsReadTheirOwnSchool(helper);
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
    public static void aBoundHighCircleCastIsAdmittedAtChannelingOne(GameTestHelper helper) {
        if (!skipped(helper, IRONS)) IronsDeckChecks.aBoundHighCircleCastIsAdmittedAtChannelingOne(helper);
    }

    @GameTest(template = "empty")
    public static void aTwinWandCastsBothCards(GameTestHelper helper) {
        if (!skipped(helper, IRONS)) IronsDeckChecks.aTwinWandCastsBothCards(helper);
    }

    @GameTest(template = "empty")
    public static void aHalfBurnHalvesACardsResonance(GameTestHelper helper) {
        if (!skipped(helper, IRONS)) IronsDeckChecks.aHalfBurnHalvesACardsResonance(helper);
    }

    @GameTest(template = "empty")
    public static void aTimerCardGoesOffABeatLater(GameTestHelper helper) {
        if (!skipped(helper, IRONS)) IronsDeckChecks.aTimerCardGoesOffABeatLater(helper);
    }

    @GameTest(template = "empty")
    public static void aChargedStaffCastsLevelsHigherForFree(GameTestHelper helper) {
        if (!skipped(helper, IRONS)) IronsDeckChecks.aChargedStaffCastsLevelsHigherForFree(helper);
    }

    @GameTest(template = "empty")
    public static void arsChargedCardAmplifiesForFree(GameTestHelper helper) {
        if (!skipped(helper, IRONS, ARS)) ArsDeckChecks.arsChargedCardAmplifiesForFree(helper);
    }

    @GameTest(template = "empty")
    public static void aParchmentOnATomePageCasts(GameTestHelper helper) {
        if (!skipped(helper, IRONS, ARS)) ArsDeckChecks.aParchmentOnATomePageCasts(helper);
    }

    @GameTest(template = "empty")
    public static void aSentryFiresAHolyCard(GameTestHelper helper) {
        if (!skipped(helper, IRONS, ARS)) IronsDeckChecks.aSentryFiresAHolyCard(helper);
    }

    @GameTest(template = "empty")
    public static void arsCirclesAndATwinWand(GameTestHelper helper) {
        if (!skipped(helper, IRONS, ARS)) ArsDeckChecks.arsCirclesAndATwinWand(helper);
    }

    @GameTest(template = "empty")
    public static void harvestingLeavesTheNextShootAlone(GameTestHelper helper) {
        if (!skipped(helper, IRONS, ARS)) ArsConditionChecks.harvestingLeavesTheNextShootAlone(helper);
    }

    @GameTest(template = "empty")
    public static void aSwitchThatIsAlreadyOnStaysOn(GameTestHelper helper) {
        if (!skipped(helper, IRONS, ARS)) ArsConditionChecks.aSwitchThatIsAlreadyOnStaysOn(helper);
    }

    @GameTest(template = "empty")
    public static void guardedTouchRespectsTheNearerBlock(GameTestHelper helper) {
        if (!skipped(helper, IRONS, ARS)) ArsConditionChecks.guardedTouchRespectsTheNearerBlock(helper);
    }

    @GameTest(template = "empty")
    public static void botaniaManaItemsDrawOnTheOneBar(GameTestHelper helper) {
        if (!skipped(helper, IRONS, BOTANIA)) ManaItemChecks.manaItemsDrawOnTheOneBar(helper);
    }

    @GameTest(template = "empty")
    public static void aSigilDrawsOnTheOneBar(GameTestHelper helper) {
        if (!skipped(helper, IRONS, VITAE)) SigilConcentrationChecks.aSigilDrawsOnTheOneBar(helper);
    }

    @GameTest(template = "empty")
    public static void aSecondSigilEndsTheFirst(GameTestHelper helper) {
        if (!skipped(helper, VITAE)) SigilConcentrationChecks.aSecondSigilEndsTheFirst(helper);
    }

    @GameTest(template = "empty")
    public static void aShortSigilActivationPays(GameTestHelper helper) {
        if (!skipped(helper, IRONS, VITAE)) SigilConcentrationChecks.aShortSigilActivationPays(helper);
    }

    /** #874: the held sigils borrowed from Animus. */
    @GameTest(template = "empty")
    public static void theHeldSigilsAreToggles(GameTestHelper helper) {
        if (!skipped(helper, VITAE)) com.cybersicilian.exile_core.compat.vitae.HeldSigilChecks.theHeldSigilsAreToggles(helper);
    }

    @GameTest(template = "empty")
    public static void aCleansingSigilLiftsPoison(GameTestHelper helper) {
        if (!skipped(helper, VITAE)) com.cybersicilian.exile_core.compat.vitae.HeldSigilChecks.cleansingLiftsPoison(helper);
    }

    @GameTest(template = "empty")
    public static void aMendingSigilMendsTheMostWorn(GameTestHelper helper) {
        if (!skipped(helper, VITAE)) com.cybersicilian.exile_core.compat.vitae.HeldSigilChecks.mendingMendsTheMostWorn(helper);
    }
}
