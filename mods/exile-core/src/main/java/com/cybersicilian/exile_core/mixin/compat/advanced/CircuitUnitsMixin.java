package com.cybersicilian.exile_core.mixin.compat.advanced;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Create Advanced Electricity's marked readouts distinguish amounts from rates here.
 * Its selectable electrical model and simulated wire readings are left untouched. */
@Pseudo
@Mixin(targets = "de.nightstudio.light_bulb_addon_create_crafts_and__addions.energy.EnergyUnits", remap = false)
abstract class CircuitUnitsMixin {
    @Inject(method = "rate(D)Ljava/lang/String;", at = @At("HEAD"), cancellable = true)
    private static void exile$power(double value, CallbackInfoReturnable<String> cir) {
        cir.setReturnValue(EnergyUnits.watts(value));
    }

    @Inject(method = "amount(D)Ljava/lang/String;", at = @At("HEAD"), cancellable = true)
    private static void exile$stored(double value, CallbackInfoReturnable<String> cir) {
        cir.setReturnValue(EnergyUnits.joules(value));
    }
}
