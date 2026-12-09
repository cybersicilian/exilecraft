package com.cybersicilian.exile_core.mixin.compat.create;

import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.contraptions.bearing.WindmillBearingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A windmill bearing never glues blocks to itself as sails (docs/windmills.md): a mill's sails are the formed
 * windmill's own model, and a bearing outside a mill gives nothing ({@link WindshaftSpeedMixin}). Mechanical and
 * clockwork bearings assemble as before. Applied only with Create loaded.
 */
@Mixin(value = MechanicalBearingBlockEntity.class, remap = false)
abstract class WindshaftAssembleMixin {
    @Inject(method = "assemble", at = @At("HEAD"), cancellable = true)
    private void exile$noGluedSails(CallbackInfo ci) {
        if ((Object) this instanceof WindmillBearingBlockEntity) ci.cancel();
    }
}
