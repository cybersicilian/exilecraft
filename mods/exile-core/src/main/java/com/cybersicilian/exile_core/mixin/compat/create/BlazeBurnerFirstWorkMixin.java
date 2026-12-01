package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.MachineRuns;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A blaze burner's first work is the first fuel it really takes (#1378, {@link MachineRuns#worked}). */
@Mixin(value = BlazeBurnerBlockEntity.class, remap = false)
abstract class BlazeBurnerFirstWorkMixin {
    @Unique private boolean exile$worked;

    @Inject(method = "tryUpdateFuel", at = @At("RETURN"))
    private void exile$firstWork(ItemStack stack, boolean forceOverflow, boolean simulate, CallbackInfoReturnable<Boolean> cir) {
        if (!exile$worked && !simulate && cir.getReturnValueZ()) exile$worked = MachineRuns.worked((BlockEntity) (Object) this);
    }
}
