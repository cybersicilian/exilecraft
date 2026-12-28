package com.cybersicilian.exile_core.mixin.compat.moonlight;

import com.cybersicilian.exile_core.budget.SwapInput;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = "net.mehvahdjukaar.moonlight.api.resources.recipe.BlockTypeSwapIngredient", remap = false)
abstract class SwapInputMixin implements SwapInput {
    @Shadow @Final protected Ingredient inner;
    @Shadow private List<ItemStack> items;

    @Override public Ingredient exile$uncachedInput() {
        return items == null ? inner : null;
    }
}
