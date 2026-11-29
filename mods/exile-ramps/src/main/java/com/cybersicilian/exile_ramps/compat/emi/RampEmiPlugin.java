package com.cybersicilian.exile_ramps.compat.emi;

import com.cybersicilian.exile_ramps.ExileRamps;
import com.cybersicilian.exile_ramps.RampItem;
import com.cybersicilian.exile_ramps.RampMaterial;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;

/**
 * Ramps in EMI (#398). {@link RampRecipe} is one special recipe for every stairs block, which EMI can't read, so each
 * stairs item gets its own shapeless crafting page: two of it make one ramp of it. Ramps differ only by their material
 * component, so EMI compares that, and each material's ramp is its own entry.
 */
@EmiEntrypoint
public final class RampEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        registry.setDefaultComparison(RampRegistry.RAMP_ITEM.get(), Comparison.compareComponents());
        for (Item stairs : RampMaterial.allStairs()) {
            if (!(stairs instanceof BlockItem block)) continue;
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(stairs);
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ExileRamps.MODID,
                    "/ramp/" + key.getNamespace() + "/" + key.getPath());
            List<EmiIngredient> in = Collections.nCopies(RampRecipe.STAIRS, EmiStack.of(stairs));
            registry.addRecipe(new EmiCraftingRecipe(in, EmiStack.of(RampItem.of(block.getBlock())), id, true));
        }
    }
}
