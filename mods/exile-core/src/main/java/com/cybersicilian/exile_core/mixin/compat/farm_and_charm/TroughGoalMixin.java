package com.cybersicilian.exile_core.mixin.compat.farm_and_charm;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.satisfy.farm_and_charm.core.entity.ai.ApproachFeedingTroughGoal", remap = false)
abstract class TroughGoalMixin {
    // Even old pens use Animal Feeding Trough. Leave the independent water-trough goal alone.
    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true, require = 1)
    private void exile$oneFeeder(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}
