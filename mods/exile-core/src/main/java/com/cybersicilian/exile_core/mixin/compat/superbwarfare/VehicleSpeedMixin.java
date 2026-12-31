package com.cybersicilian.exile_core.mixin.compat.superbwarfare;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ground and aircraft HUDs pass signed km/h to the same label helper. Leave their physics alone. */
@Pseudo
@Mixin(targets = "com.atsuishio.superbwarfare.tools.FormatTool", remap = false)
abstract class VehicleSpeedMixin {
    @Inject(method = "format0D(DLjava/lang/String;)Ljava/lang/String;", at = @At("HEAD"), cancellable = true)
    private static void exile$speed(double value, String suffix, CallbackInfoReturnable<String> cir) {
        if (suffix.trim().equals("km/h")) cir.setReturnValue(PhysicalUnits.SPEED.show(value / 3.6, 1));
    }
}
