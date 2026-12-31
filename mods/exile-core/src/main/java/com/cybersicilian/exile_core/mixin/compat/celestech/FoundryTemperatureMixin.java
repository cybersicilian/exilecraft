package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.crist.celestech.cliente.fundicion.FundicionScreen", remap = false)
abstract class FoundryTemperatureMixin {
    @Inject(method = "kelvin", at = @At("HEAD"), cancellable = true)
    private static void exile$temperature(float kelvin, CallbackInfoReturnable<String> cir) {
        cir.setReturnValue(PhysicalUnits.CELSIUS.show(kelvin - 273.15, 2));
    }
}
