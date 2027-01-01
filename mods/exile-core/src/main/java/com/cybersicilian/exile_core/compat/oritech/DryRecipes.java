package com.cybersicilian.exile_core.compat.oritech;

import java.lang.reflect.Constructor;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

/** The same dry recipe constructor exists on the 1.2.14 pack and the 1.2.15 fork.
 * Keep this bridge independent of Create, including when the package adapter is absent. */
final class DryRecipes {
    private DryRecipes() {}
    private static Constructor<?> factory;
    private static boolean unavailable;

    @Nullable static RecipeHolder<?> single(ResourceLocation type,ResourceLocation id,int ticks,ItemStack in,ItemStack out) {
        if (unavailable || !BuiltInRegistries.RECIPE_TYPE.containsKey(type)) return null;
        try {
            if (factory==null) {
                String root="rearth.oritech.";
                factory=Class.forName(root+"init.recipes.OritechRecipe").getConstructor(int.class,List.class,List.class,
                        Class.forName(root+"init.recipes.OritechRecipeType"),Class.forName(root+"util.FluidIngredient"),List.class);
            }
            var exact=DataComponentIngredient.of(true,in.copyWithCount(1));
            var recipe=(Recipe<?>)factory.newInstance(ticks,List.of(exact),List.of(out),
                    BuiltInRegistries.RECIPE_TYPE.get(type),null,List.of());
            return new RecipeHolder<>(id,recipe);
        } catch (ReflectiveOperationException | IllegalArgumentException invalid) {
            unavailable=true;
            com.mojang.logging.LogUtils.getLogger().error("Unsupported Oritech dry recipe. Leaving inputs intact.",invalid);
            return null;
        }
    }
}
