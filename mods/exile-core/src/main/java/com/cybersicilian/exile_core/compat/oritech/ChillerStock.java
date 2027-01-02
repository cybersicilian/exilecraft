package com.cybersicilian.exile_core.compat.oritech;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Public member access for the optional 1.2.14 provider. Resolved only when a cooler
 * asks for work. The native machine remains the sole owner of fluid and inventory.
 */
public final class ChillerStock {
    private ChillerStock() {}

    private record Access(Method ingredient, Method amount, Field inventory, Method limit) {
        private static Access resolve() {
            try {
                var loader = ChillerStock.class.getClassLoader();
                var recipe = Class.forName("rearth.oritech.init.recipes.OritechRecipe", false, loader);
                var cooler = Class.forName("rearth.oritech.block.entity.processing.CoolerBlockEntity", false, loader);
                var input = recipe.getMethod("getFluidInput");
                var stock = cooler.getField("inventory");
                return new Access(input, input.getReturnType().getMethod("amount"),
                        stock, stock.getType().getMethod("getSlotLimit", int.class));
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Industrial Chiller provider mismatch", ex);
            }
        }
    }
    private static final Access NATIVE = Access.resolve();

    private static boolean usesFluid(RecipeHolder<?> recipe) {
        try {
            var ingredient = NATIVE.ingredient().invoke(recipe.value());
            return ingredient != null && ((Number) NATIVE.amount().invoke(ingredient)).longValue() > 0;
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Cannot confirm chiller fluid requirement", ex);
        }
    }

    public static List<RecipeHolder<?>> recipes(List<RecipeHolder<?>> recipes) {
        // Leave the usual native list alone. A dry recipe cannot hide a matching wet one.
        for (var holder : recipes) {
            if (!usesFluid(holder)) return recipes.stream().filter(ChillerStock::usesFluid).toList();
        }
        return recipes;
    }

    public static boolean fits(Object cooler, ItemStack result) {
        if (result.isEmpty()) return false;
        try {
            var inventory = (Container) NATIVE.inventory().get(cooler);
            var present = inventory.getItem(0);
            if (!present.isEmpty() && !ItemStack.isSameItemSameComponents(present, result)) return false;
            int limit = (int) NATIVE.limit().invoke(inventory, 0);
            return result.getCount() <= Math.min(limit, result.getMaxStackSize()) - present.getCount();
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Cannot confirm chiller output capacity", ex);
        }
    }
}
