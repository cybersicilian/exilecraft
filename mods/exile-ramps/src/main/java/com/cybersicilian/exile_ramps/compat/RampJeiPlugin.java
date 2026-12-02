package com.cybersicilian.exile_ramps.compat;

import com.cybersicilian.exile_ramps.RampDisplays;
import com.cybersicilian.exile_ramps.RampRecipe;
import com.cybersicilian.exile_ramps.RampRegistry;
import java.util.Collections;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/**
 * Ramps in the recipe viewer (#398): the Ledger in the pack, JEI without it. {@link RampRecipe} is one special recipe for
 * every stairs block, which a viewer can't read, so each stairs item gets its own shapeless crafting page
 * ({@link RampDisplays}, checked headlessly by {@code RampGameTest.viewerDisplaysCoverEveryStairs}): two of it make one
 * ramp of it. Ramps differ only by their material component, so each material's ramp is looked up on its own.
 */
@JeiPlugin
public final class RampJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() { return RampRegistry.RAMP_ITEM.getId(); }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        registration.registerSubtypeInterpreter(RampRegistry.RAMP_ITEM.get(), new ISubtypeInterpreter<ItemStack>() {
            @Override
            public Object getSubtypeData(ItemStack stack, UidContext context) { return stack.getComponentsPatch(); }

            @Override
            @Deprecated
            public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) { return stack.getComponentsPatch().toString(); }
        });
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        List<RecipeHolder<CraftingRecipe>> pages = RampDisplays.all().stream().map(d -> new RecipeHolder<CraftingRecipe>(d.id(),
                new ShapelessRecipe("", CraftingBookCategory.BUILDING, d.ramp(),
                        NonNullList.copyOf(Collections.nCopies(RampRecipe.STAIRS, Ingredient.of(d.stairs())))))).toList();
        registration.addRecipes(RecipeTypes.CRAFTING, pages);
    }
}
