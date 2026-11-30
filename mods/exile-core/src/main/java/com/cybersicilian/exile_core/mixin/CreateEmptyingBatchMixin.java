package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.FluidBatch;
import com.cybersicilian.exile_core.food.FoodFluids;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A spoiling bowl or bottle emptied by Create (an item drain, or by hand into a tank) pours a fluid that keeps its
 * batch day (#1051). The batch is read from the item on the way in, before the recipe shrinks it, and put on a copy
 * of the fluid the recipe or the item's fluid handler gives (the recipe's own stack is shared, so never changed).
 * Only vanilla and NeoForge types are named; Pseudo, {@code require = 0}: skipped without Create.
 */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.fluids.transfer.GenericItemEmptying", remap = false)
abstract class CreateEmptyingBatchMixin {
    @Inject(method = "emptyItem", at = @At("HEAD"), require = 0)
    private static void exile$readBatch(Level level, ItemStack stack, boolean simulate, CallbackInfoReturnable<?> cir,
                                        @Share("batch") LocalRef<FluidBatch> batch) {
        batch.set(FoodFluids.batchOf(level, stack));
    }

    @ModifyExpressionValue(method = "emptyItem", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/fluids/transfer/EmptyingRecipe;getResultingFluid()Lnet/neoforged/neoforge/fluids/FluidStack;"))
    private static FluidStack exile$recipeFluid(FluidStack fluid, @Share("batch") LocalRef<FluidBatch> batch) {
        return FoodFluids.withBatch(fluid, batch.get());
    }

    @ModifyExpressionValue(method = "emptyItem", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/fluids/capability/IFluidHandlerItem;drain(ILnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/neoforged/neoforge/fluids/FluidStack;"))
    private static FluidStack exile$drainedFluid(FluidStack fluid, @Share("batch") LocalRef<FluidBatch> batch) {
        return FoodFluids.withBatch(fluid, batch.get());
    }
}
