package com.cybersicilian.exile_core.mixin;

import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Lets {@link com.cybersicilian.exile_core.crafting.IngredientSwaps} re-point a smelting, blasting, smoking or campfire
 * recipe's one ingredient: its {@code getIngredients()} is a fresh list on every call, so only the field reaches it
 * (#1624).
 */
@Mixin(AbstractCookingRecipe.class)
public interface AbstractCookingRecipeAccess {
    @Mutable
    @Accessor("ingredient")
    void exile$setIngredient(Ingredient ingredient);
}
