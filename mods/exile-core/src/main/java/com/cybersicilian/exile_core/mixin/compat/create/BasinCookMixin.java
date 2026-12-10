package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.BasinCooking;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Food a mixer or press makes in a basin is cooked as it goes into the output (#2924, {@link BasinCooking}). */
@Mixin(value = BasinBlockEntity.class, remap = false)
abstract class BasinCookMixin {
    @Inject(method = "acceptOutputs", at = @At("HEAD"))
    private void exile$cook(List<ItemStack> outputItems, List<FluidStack> outputFluids, boolean simulate,
                            CallbackInfoReturnable<Boolean> cir) {
        if (!simulate) BasinCooking.outputs((BasinBlockEntity) (Object) this, outputItems);
    }
}
