package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.MachineRuns;
import com.simibubi.create.content.kinetics.waterwheel.WaterWheelBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A water wheel's first work is the first time flowing water turns it (#1378, {@link MachineRuns#worked}). Only the
 * large wheel has a {@code first_run} value; the small one passes through and pays nothing. Runs when the flow changes,
 * not each tick.
 */
@Mixin(value = WaterWheelBlockEntity.class, remap = false)
abstract class WaterWheelFirstWorkMixin {
    @Unique private boolean exile$worked;

    @Inject(method = "setFlowScoreAndUpdate", at = @At("TAIL"))
    private void exile$firstWork(int score, CallbackInfo ci) {
        WaterWheelBlockEntity self = (WaterWheelBlockEntity) (Object) this;
        if (!exile$worked && self.getGeneratedSpeed() != 0) exile$worked = MachineRuns.worked(self);
    }
}
