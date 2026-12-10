package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Verdigris alloy's Sunfed (#934): a sunlit hit is a quarter stronger and a shaded one plain; four sunlit plates spare
 * a fifth of a hit; and a verdigris alloy blade carries the trait.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class SunfedGameTest {
    private SunfedGameTest() {
    }

    @GameTest(template = "empty")
    public static void sunfedFeedsOnDaylight(GameTestHelper helper) {
        helper.assertTrue(SunfedModifier.fed(8F, true) == 10F, "a sunlit hit is a quarter stronger: " + SunfedModifier.fed(8F, true));
        helper.assertTrue(SunfedModifier.fed(8F, false) == 8F, "a shaded hit is plain");
        helper.assertTrue(Math.abs(SunfedModifier.warded(10F, 4) - 8F) < 1e-4F, "a sunlit full set spares a fifth: "
                + SunfedModifier.warded(10F, 4));
        helper.assertTrue(SunfedModifier.warded(10F, 0) == 10F, "no plates, no ward");
        ItemStack sword = FightVerbsGameTest.build(helper, "tconstruct:sword", "exile_tinkers:verdigris_alloy", "tconstruct:wood", "tconstruct:wood");
        helper.assertTrue(ToolStack.from(sword).getModifierLevel(TinkersModifiers.SUNFED) == 1, "a verdigris alloy blade is Sunfed");
        helper.succeed();
    }
}
