package com.cybersicilian.exile_tinkers.recipes;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.recipe.modifiers.adding.ModifierRecipe;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.item.ModifierCrystalItem;

@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ModifierCrystalGameTest {
    private ModifierCrystalGameTest() {}

    @GameTest(template = "empty")
    public static void crystalRecipesLoadAndRequireTheirOwnModifier(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        ItemStack blank = new ItemStack(TinkerModifiers.modifierCrystal.asItem());
        ItemStack other = ModifierCrystalItem.withModifier(new ModifierId("tconstruct", "haste"));
        for (String name : List.of(
                "afterimage", "afterring", "anchorline", "brittle_cast", "close_order", "concord", "cradling",
                "crosswind", "encore", "gaff", "gale_step", "glare", "interred", "lampbearer", "levied",
                "lockspring", "overreach", "pincer", "return_stroke", "returning", "rewake", "smother",
                "smoulder", "tail_lamp", "thrown_voice", "tithing", "undertow", "windward")) {
            var id = ExileTinkers.id("modifiers/" + name);
            var recipe = recipes.byKey(id).orElseThrow(() -> new AssertionError("Missing recipe " + id)).value();
            var expected = new ModifierCrystalIngredient(new ModifierId(ExileTinkers.id(name)));
            helper.assertTrue(recipe instanceof ModifierRecipe modifier && modifier.getInputCount() == 1
                    && modifier.getDisplayItems(0).stream().anyMatch(expected::test), "Wrong crystal for " + id);

            ItemStack crystal = ModifierCrystalItem.withModifier(expected.modifier());
            ItemStack copy = new ItemStack(Items.STICK);
            copy.set(DataComponents.CUSTOM_DATA, crystal.get(DataComponents.CUSTOM_DATA));
            helper.assertTrue(expected.test(crystal) && !expected.test(blank) && !expected.test(other)
                    && !expected.test(copy), "Crystal matching failed for " + id);
        }
        helper.succeed();
    }
}
