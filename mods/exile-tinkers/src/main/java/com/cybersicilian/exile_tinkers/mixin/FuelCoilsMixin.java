package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_tinkers.upgrade.PyrrhiumFoundry;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.mantle.block.entity.MantleBlockEntity;
import slimeknights.tconstruct.smeltery.block.entity.module.FuelModule;

/**
 * A Tinkers foundry, smeltery or melter heated by a closed Pyrrhium coil ring runs fuel-free at the ring's
 * temperature (Starfire = 2000 °C, exceeding Blazing Blood without a blaze, #448 / #3297).
 */
@Mixin(value = FuelModule.class, remap = false)
abstract class FuelCoilsMixin {
    @Shadow(remap = false)
    @Final
    protected MantleBlockEntity parent;

    @Inject(method = "hasFuel", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void exile_tinkers$coilHasFuel(CallbackInfoReturnable<Boolean> cir) {
        if (PyrrhiumFoundry.temperature(parent) > 0) cir.setReturnValue(true);
    }

    @Inject(method = "getTemperature", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void exile_tinkers$coilTemperature(CallbackInfoReturnable<Integer> cir) {
        int coil = PyrrhiumFoundry.temperature(parent);
        if (coil > cir.getReturnValueI()) cir.setReturnValue(coil);
    }

    @Inject(method = "getRate", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void exile_tinkers$coilRate(CallbackInfoReturnable<Integer> cir) {
        int rate = PyrrhiumFoundry.rate(parent);
        if (rate > cir.getReturnValueI()) cir.setReturnValue(rate);
    }

    @Inject(method = "findFuel", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void exile_tinkers$coilFindFuel(boolean consume, CallbackInfoReturnable<Integer> cir) {
        int coil = PyrrhiumFoundry.temperature(parent);
        if (coil > cir.getReturnValueI()) cir.setReturnValue(coil);
    }

    @Inject(method = "decreaseFuel", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void exile_tinkers$coilFreeFuel(int amount, CallbackInfo ci) {
        if (PyrrhiumFoundry.temperature(parent) > 0) ci.cancel();
    }
}
