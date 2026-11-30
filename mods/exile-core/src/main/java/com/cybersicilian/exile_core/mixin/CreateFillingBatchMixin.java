package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.FluidBatch;
import com.cybersicilian.exile_core.food.FoodFluids;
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
 * A bowl or bottle Create fills from a food fluid (a spout's filling recipe, or by hand from a tank) takes the fluid's
 * batch day (#1051). The batch is read before the fill shrinks the fluid (the spout passes its tank's own stack, which
 * may run empty). Only vanilla and NeoForge types are named; Pseudo, {@code require = 0}: skipped without Create.
 */
@Pseudo
@Mixin(targets = {"com.simibubi.create.content.fluids.spout.FillingBySpout",
        "com.simibubi.create.content.fluids.transfer.GenericItemFilling"}, remap = false)
abstract class CreateFillingBatchMixin {
    @Inject(method = "fillItem", at = @At("HEAD"), require = 0)
    private static void exile$readBatch(Level level, int amount, ItemStack stack, FluidStack fluid,
                                        CallbackInfoReturnable<ItemStack> cir, @Share("batch") LocalRef<FluidBatch> batch) {
        batch.set(FoodFluids.batch(fluid));
    }

    @Inject(method = "fillItem", at = @At("RETURN"), require = 0)
    private static void exile$stampFilled(Level level, int amount, ItemStack stack, FluidStack fluid,
                                          CallbackInfoReturnable<ItemStack> cir, @Share("batch") LocalRef<FluidBatch> batch) {
        FoodFluids.stampFilled(batch.get(), cir.getReturnValue());
    }
}
