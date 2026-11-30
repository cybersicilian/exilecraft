package com.cybersicilian.exile_ramps.compat.emi;

import com.cybersicilian.exile_ramps.RampDisplays;
import com.cybersicilian.exile_ramps.RampRecipe;
import com.cybersicilian.exile_ramps.RampRegistry;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiCraftingRecipe;
import dev.emi.emi.api.stack.Comparison;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import java.util.Collections;
import java.util.List;

/**
 * Ramps in EMI (#398). {@link RampRecipe} is one special recipe for every stairs block, which EMI can't read, so each
 * stairs item gets its own shapeless crafting page ({@link RampDisplays}, checked headlessly by
 * {@code RampGameTest.viewerDisplaysCoverEveryStairs}): two of it make one ramp of it. Ramps differ only by their
 * material component, so EMI compares that, and each material's ramp is its own entry.
 */
@EmiEntrypoint
public final class RampEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        registry.setDefaultComparison(RampRegistry.RAMP_ITEM.get(), Comparison.compareComponents());
        for (RampDisplays.Display d : RampDisplays.all()) {
            List<EmiIngredient> in = Collections.nCopies(RampRecipe.STAIRS, EmiStack.of(d.stairs()));
            registry.addRecipe(new EmiCraftingRecipe(in, EmiStack.of(d.ramp()), d.id(), true));
        }
    }
}
