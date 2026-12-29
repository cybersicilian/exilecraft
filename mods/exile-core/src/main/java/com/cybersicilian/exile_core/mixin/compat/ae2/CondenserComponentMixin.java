package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.blockentity.misc.CondenserBlockEntity;
import appeng.util.inv.AppEngInternalInventory;
import com.cybersicilian.exile_core.compat.ae2.Ae2Cells;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** AE2 clamps its charge to this value before it checks for a complete output. */
@Mixin(value = CondenserBlockEntity.class, remap = false)
abstract class CondenserComponentMixin {
    @Shadow @Final private AppEngInternalInventory storageSlot;

    @ModifyReturnValue(method = "getStorage()D", at = @At("RETURN"))
    private double exile$oneBatch(double ordinary) {
        return Ae2Cells.condenserCapacity(storageSlot.getStackInSlot(0), ordinary);
    }
}
