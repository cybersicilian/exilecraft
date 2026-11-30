package com.cybersicilian.exile_core.crafting.rules;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The recipe rules run inside the real recipe load: Core's own rule file
 * ({@code data/exile_core/exile/recipe_rules/exile_core.json}) removes vanilla's brewing stand and cauldron recipes,
 * and a recipe no rule names is still there.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class RecipeRulesGameTest {
    private RecipeRulesGameTest() {}

    @GameTest(template = "empty")
    public static void ruleFilesRemoveRecipesById(GameTestHelper h) {
        RecipeManager recipes = h.getLevel().getRecipeManager();
        for (String gone : new String[] {"minecraft:brewing_stand", "minecraft:cauldron"}) {
            h.assertTrue(recipes.byKey(ResourceLocation.parse(gone)).isEmpty(), gone + " should be removed by a rule");
        }
        h.assertTrue(recipes.byKey(ResourceLocation.parse("minecraft:crafting_table")).isPresent(),
                "a recipe no rule names stays");
        RecipeRuleFiles.Stats stats = RecipeRuleFiles.last();
        h.assertTrue(stats.files() >= 1, "Core's rule file was read");
        h.assertTrue(stats.removedById() >= 2, "the load counted its removals, got " + stats.removedById());
        h.succeed();
    }
}
