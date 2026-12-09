package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.menu.me.items.CraftingTermMenu;
import com.cybersicilian.exile_core.compat.ae2.Ae2Grid;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Optional;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The crafting terminal shows only what your own grid makes (#953, {@link Ae2Grid}): the recipe AE2 finds for the
 * terminal's grid passes through {@link Ae2Grid#own} before the result is shown. AE2 19.2; applied only with AE2
 * ({@code CompatMixinPlugin}); {@code require = 0} so an AE2 update loses the rule, not the game.
 * {@link CraftingTermSlotGridMixin} holds the result slot's own lookup to the same rule.
 */
@Mixin(value = CraftingTermMenu.class, remap = false)
abstract class CraftingTermGridMixin {
    @ModifyExpressionValue(method = "updateCurrentRecipeAndOutput", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/crafting/RecipeManager;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;"))
    private Optional<RecipeHolder<CraftingRecipe>> exile$ownGrid(Optional<RecipeHolder<CraftingRecipe>> found,
                                                                 @Local CraftingInput input) {
        CraftingTermMenu menu = (CraftingTermMenu) (Object) this;
        return Ae2Grid.own(menu.getPlayer(), input, menu.getPlayer().level(), found);
    }
}
