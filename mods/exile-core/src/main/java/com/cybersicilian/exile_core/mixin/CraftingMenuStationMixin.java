package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.crafting.StationAssignments;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Optional;
import com.cybersicilian.exile_core.food.DishIngredients;
import com.cybersicilian.exile_core.food.FoodStacks;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's crafting grids (the inventory's 2x2, now shut, and any crafting menu) are "your own grid": they make only
 * what {@link StationAssignments} allows {@link StationAssignments#HAND}. A recipe that belongs to a station crafts
 * only there. When the first match is a station's, another match your own grid may make (a recipe your
 * hands own over a station's on the same items) is used instead.
 */
@Mixin(CraftingMenu.class)
abstract class CraftingMenuStationMixin {
    @ModifyExpressionValue(method = "slotChangedCraftingGrid", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/crafting/RecipeManager;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/crafting/RecipeHolder;)Ljava/util/Optional;"))
    private static Optional<RecipeHolder<CraftingRecipe>> exile$ownGridOnly(Optional<RecipeHolder<CraftingRecipe>> found,
                                                                            @Local(argsOnly = true) Level level,
                                                                            @Local(argsOnly = true) CraftingContainer grid) {
        return StationAssignments.INSTANCE.forOwnGrid(found, level, grid.asCraftInput());
    }

    /** Record the actual grid on the result, before a shift-click moves it and the event sees only a copy. */
    @ModifyArg(method = "slotChangedCraftingGrid", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/ResultContainer;setItem(ILnet/minecraft/world/item/ItemStack;)V"))
    private static ItemStack exile$dish(ItemStack result, @Local(argsOnly = true) CraftingContainer grid) {
        var food = FoodStacks.food(result);
        if (food == null || !food.tier().isDish()) return result;
        var input = new java.util.ArrayList<ItemStack>();
        for (int i=0;i<grid.getContainerSize();i++) input.add(grid.getItem(i));
        DishIngredients.record(result,input);
        return result;
    }
}
