package com.cybersicilian.exile_lens;

import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import net.minecraft.resources.ResourceLocation;

/**
 * A tour step that opens EMI, so recipe pages can be shot unattended like terrain: "@emi category &lt;id&gt;" shows a
 * recipe category's first page, "@emi recipe &lt;id&gt;" the page holding one recipe. Only loaded when EMI is installed
 * (LensClient checks); EMI is compile-only here.
 */
final class LensEmi {
    private LensEmi() {}

    /** Runs one "@emi" step; false (and a log line) when the category or recipe is unknown or EMI is still loading. */
    static boolean open(String what, String id) {
        if (!EmiApi.getRecipeManager().getCategories().iterator().hasNext()) {
            ExileLens.LOGGER.warn("Exile Lens: EMI has not loaded its recipes yet");
            return false;
        }
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) {
            ExileLens.LOGGER.warn("Exile Lens: bad EMI id {}", id);
            return false;
        }
        if (what.equals("category")) {
            for (EmiRecipeCategory c : EmiApi.getRecipeManager().getCategories()) {
                if (c.getId().equals(rl)) {
                    int n = EmiApi.getRecipeManager().getRecipes(c).size();
                    ExileLens.LOGGER.info("Exile Lens: EMI category {} ({} recipes)", rl, n);
                    EmiApi.displayRecipeCategory(c);
                    return true;
                }
            }
        } else if (what.equals("recipe")) {
            EmiRecipe r = EmiApi.getRecipeManager().getRecipe(rl);
            if (r != null) {
                EmiApi.displayRecipe(r);
                return true;
            }
        }
        ExileLens.LOGGER.warn("Exile Lens: no EMI {} {}", what, rl);
        return false;
    }
}
