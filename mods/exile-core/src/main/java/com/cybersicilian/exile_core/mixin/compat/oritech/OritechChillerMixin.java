package com.cybersicilian.exile_core.mixin.compat.oritech;

import com.cybersicilian.exile_core.compat.oritech.ChillerStock;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Stock 1.2.14 only. The fork carries the guards on its own native path. */
@Pseudo
@Mixin(targets = "rearth.oritech.block.entity.processing.CoolerBlockEntity", remap = false)
abstract class OritechChillerMixin {
    @Shadow protected abstract Optional<RecipeHolder<?>> getRecipe();

    @ModifyExpressionValue(method = "getRecipe", require = 1, allow = 1, at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/item/crafting/RecipeManager;getRecipesFor(" +
            "Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;" +
            "Lnet/minecraft/world/level/Level;)Ljava/util/List;"))
    private List<RecipeHolder<?>> exile$wetProcesses(List<RecipeHolder<?>> choices) {
        return ChillerStock.recipes(choices);
    }

    // A failed tank match must never fall back to the item-only base selection.
    @Inject(method = "getRecipe", cancellable = true, require = 1, allow = 1, at = @At(value = "INVOKE", target =
            "Lrearth/oritech/block/base/entity/MultiblockMachineEntity;getRecipe()Ljava/util/Optional;"))
    private void exile$noDryFallback(CallbackInfoReturnable<Optional<RecipeHolder<?>>> callback) {
        callback.setReturnValue(Optional.empty());
    }

    // The same recipe object must still be available for every extra chamber.
    @Inject(method = "processCraftInstance", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private void exile$recheckTank(@Coerce Object recipe, CallbackInfoReturnable<Boolean> callback) {
        var live = getRecipe();
        if (live.isEmpty() || live.get().value() != recipe) callback.setReturnValue(false);
    }

    // Check the actual product after output modifiers. Native early return precedes either extraction.
    @ModifyExpressionValue(method = "processCraftInstance", require = 1, allow = 1, at = @At(value = "INVOKE", target =
            "Lrearth/oritech/block/entity/processing/CoolerBlockEntity;getCraftingResults(" +
            "Lrearth/oritech/init/recipes/OritechRecipe;)Ljava/util/List;"))
    private List<ItemStack> exile$readyHatch(List<ItemStack> results) {
        return results.isEmpty() || ChillerStock.fits(this, results.getFirst()) ? results : List.of();
    }
}
