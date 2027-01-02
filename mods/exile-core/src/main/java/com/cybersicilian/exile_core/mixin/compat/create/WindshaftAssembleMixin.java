package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.power.wind.WindShafts;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.contraptions.bearing.WindmillBearingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep the legacy tower's own sails exclusive; all other bearings use Create assembly. */
@Mixin(value = MechanicalBearingBlockEntity.class, remap = false)
abstract class WindshaftAssembleMixin {
    @Inject(method = "assemble", at = @At("HEAD"), cancellable = true)
    private void exile$noGluedSails(CallbackInfo ci) {
        if ((Object) this instanceof WindmillBearingBlockEntity bearing && WindShafts.owned(bearing)) ci.cancel();
    }
}
