package com.cybersicilian.exile_lens;

import com.cybersicilian.exile_core.ledger.client.LedgerRecipes;
import com.cybersicilian.exile_core.recipes.Known;
import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.RecipeBook.Look;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * Tour steps that open the Ledger's recipe pages, so they can be shot unattended like terrain: "@recipes kind &lt;id&gt;"
 * shows a kind's first leaves, "@recipes recipe &lt;id&gt;" one of the pack's own pages, "@recipes catalogue [words]" the
 * Catalogue (searched), "@recipes plan" the Plan and "@recipes all" counts everything as met. Only loaded when Exile Core is there (LensClient checks).
 */
final class LensRecipes {
    private LensRecipes() {}

    /** Runs one "@recipes" step; a kind or recipe that is not there is logged. */
    static void open(String what, String rest) {
        switch (what) {
            case "catalogue" -> {
                LedgerRecipes.catalogue();
                LedgerRecipes.search(rest);
            }
            case "plan" -> LedgerRecipes.plan();
            case "all" -> Known.forget();
            case "kind" -> kind(ResourceLocation.tryParse(rest));
            case "recipe" -> recipe(ResourceLocation.tryParse(rest));
            default -> ExileLens.LOGGER.warn("Exile Lens: no '@recipes {}'", what);
        }
    }

    private static void kind(ResourceLocation id) {
        List<PageKind> found = RecipeBook.kinds(null, Look.MAKING).stream().filter(k -> k.id().equals(id)).toList();
        if (found.isEmpty()) {
            ExileLens.LOGGER.warn("Exile Lens: no kind of recipe {}", id);
            return;
        }
        ExileLens.LOGGER.info("Exile Lens: {} ({} recipes)", id, RecipeBook.leaves(found.getFirst(), null, Look.MAKING).size());
        LedgerRecipes.show(found);
    }

    private static void recipe(ResourceLocation id) {
        RecipeBook.kinds(null, Look.MAKING).stream().flatMap(k -> RecipeBook.leaves(k, null, Look.MAKING).stream())
                .filter(l -> id != null && id.equals(l.id())).findFirst().ifPresentOrElse(
                        l -> LedgerRecipes.show(l.kind(), List.<Leaf>of(l)), () -> ExileLens.LOGGER.warn("Exile Lens: no recipe {}", id));
    }
}
