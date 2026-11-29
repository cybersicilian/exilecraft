package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.crafting.StationAssignments;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Optional;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's crafting grids (the inventory's, now one cell, and any crafting menu) are "your own grid": they make only
 * what {@link StationAssignments} allows {@link StationAssignments#HAND}. A recipe that belongs to a station crafts
 * only there. When the first match is a station's, another match your own grid may make (a log makes planks at the
 * stump, but a stump in your hands) is used instead.
 */
@Mixin(CraftingMenu.class)
abstract class CraftingMenuStationMixin {
    @ModifyExpressionValue(method = "slotChangedCraftingGrid", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/crafting/RecipeManager;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/crafting/RecipeHolder;)Ljava/util/Optional;"))
    private static Optional<RecipeHolder<CraftingRecipe>> exile$ownGridOnly(Optional<RecipeHolder<CraftingRecipe>> found,
                                                                            @Local(argsOnly = true) Level level,
                                                                            @Local(argsOnly = true) CraftingContainer grid) {
        if (found.isEmpty()) return found;
        StationAssignments s = StationAssignments.INSTANCE;
        RecipeHolder<CraftingRecipe> allowed = null;
        for (RecipeHolder<CraftingRecipe> h : level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, grid.asCraftInput(), level)) {
            if (s.owns(StationAssignments.HAND, h, level.registryAccess())) return Optional.of(h); // named for your own grid
            if (allowed == null && s.allows(StationAssignments.HAND, h, level.registryAccess())) allowed = h;
        }
        return Optional.ofNullable(allowed);
    }
}
