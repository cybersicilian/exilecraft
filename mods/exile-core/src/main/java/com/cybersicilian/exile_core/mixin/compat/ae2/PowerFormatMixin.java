package com.cybersicilian.exile_core.mixin.compat.ae2;

import com.cybersicilian.exile_core.compat.ae2.NetworkEnergy;
import appeng.util.Platform;
import com.cybersicilian.exile.rules.units.EnergyUnits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** AE's stock and network rate text use the live exchange ratio, independent of the old display toggle. */
@Mixin(value = Platform.class, remap = false)
abstract class PowerFormatMixin {
    @Inject(method = "formatPower(DZ)Ljava/lang/String;", at = @At("HEAD"), cancellable = true)
    private static void exile$networkPower(double amount, boolean rate, CallbackInfoReturnable<String> cir) {
        double fe = amount * NetworkEnergy.fePerUnit();
        cir.setReturnValue(rate ? EnergyUnits.watts(fe) : EnergyUnits.joules(fe));
    }
}
