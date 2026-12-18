package com.cybersicilian.exile_tinkers.fishing;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.modifier.FightVerbsGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/** The one fishing rod is born angling ({@link AnglingModifier}): its limb's material tier sets Fishing power. */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class AnglingGameTest {
    private AnglingGameTest() {}

    @GameTest(template = "empty")
    public static void theLimbsMaterialSetsFishingPower(GameTestHelper h) {
        h.assertTrue(AnglingModifier.power(1) == 0.0 && AnglingModifier.power(0) == 0.0, "a tier 1 limb adds no power");
        h.assertTrue(AnglingModifier.power(4) == 3 * AnglingModifier.POWER_PER_TIER, "a tier 4 limb adds three steps");
        ToolStack wood = ToolStack.from(FightVerbsGameTest.build(h, "tconstruct:fishing_rod", "tconstruct:wood", "tconstruct:string", "tconstruct:flint"));
        ToolStack iron = ToolStack.from(FightVerbsGameTest.build(h, "tconstruct:fishing_rod", "tconstruct:iron", "tconstruct:string", "tconstruct:flint"));
        h.assertTrue(wood.getModifierLevel(AnglingModifier.ID) >= 1, "the fishing rod is born angling");
        int woodTier = wood.getMaterial(0).get().getTier(), ironTier = iron.getMaterial(0).get().getTier();
        h.assertTrue(ironTier > woodTier, "iron should be a higher tier than wood: " + ironTier + " over " + woodTier);
        h.assertTrue(AnglingModifier.power(iron) == AnglingModifier.power(ironTier) && AnglingModifier.power(iron) > AnglingModifier.power(wood),
                "an iron-limbed rod should have more Fishing power than a wooden one: " + AnglingModifier.power(iron) + " over " + AnglingModifier.power(wood));
        h.succeed();
    }
}
