package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.belt.BeltHolds;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.transport.BeltInventory;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A held belt holds still (#2626, {@link BeltHolds}): its inventory neither ticks (nothing moves, is processed or leaves
 * its end) nor takes an item in, from the side or a segment, while its cargo is with the engine. Applied only with
 * Create loaded.
 */
@Mixin(value = BeltInventory.class, remap = false)
abstract class BeltHoldMixin {
    @Shadow @Final BeltBlockEntity belt;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void exile$holdStill(CallbackInfo ci) {
        if (BeltHolds.held(belt)) ci.cancel();
    }

    @Inject(method = "canInsertAt", at = @At("HEAD"), cancellable = true)
    private void exile$takeNothing(int segment, CallbackInfoReturnable<Boolean> cir) {
        if (BeltHolds.held(belt)) cir.setReturnValue(false);
    }

    @Inject(method = "canInsertAtFromSide", at = @At("HEAD"), cancellable = true)
    private void exile$takeNothingFromSide(int segment, Direction side, CallbackInfoReturnable<Boolean> cir) {
        if (BeltHolds.held(belt)) cir.setReturnValue(false);
    }
}
