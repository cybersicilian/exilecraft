package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.Vessels;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.RecipeCraftingHolder;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A cooking pot meal trains Cooking (#497), as the keg's batches do ({@link KegFermentingMixin}). Farmer's Delight's
 * {@code processCooking} returns true only when a meal finishes, after it records the recipe through the vanilla
 * {@link RecipeCraftingHolder}; that recipe's result goes to {@link Vessels#batchDone}, crediting the last player who
 * used the pot. Only vanilla types are named, so Exile Core needs no compile dependency. Pseudo: skipped without
 * Farmer's Delight; {@code require = 0} so a renamed method only loses the XP.
 */
@Pseudo
@Mixin(targets = "vectorwing.farmersdelight.common.block.entity.CookingPotBlockEntity")
abstract class CookingPotMealMixin extends BlockEntity {
    private CookingPotMealMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Inject(method = "processCooking", at = @At("RETURN"), require = 0)
    private void exile$mealCooked(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || level == null || level.isClientSide()) return;
        RecipeHolder<?> recipe = ((RecipeCraftingHolder) (Object) this).getRecipeUsed();
        if (recipe != null) Vessels.batchDone(this, recipe.value().getResultItem(level.registryAccess()));
    }
}
