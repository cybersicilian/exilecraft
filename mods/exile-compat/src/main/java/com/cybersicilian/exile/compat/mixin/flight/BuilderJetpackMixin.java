package com.cybersicilian.exile.compat.mixin.flight;

import com.cybersicilian.exile.compat.flight.HoverContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only Create Jetpack 5.2.1. Preserve FlightLib's controls, air checks, sounds and fuel consumption. */
@Pseudo
@Mixin(targets = "com.possible_triangle.create_jetpack.item.JetpackItem", remap = false)
public abstract class BuilderJetpackMixin {
    // Even the config minimum of 1 adds velocity every 15 ticks. FlightLib uses zero to disable the boost.
    @Inject(method = "elytraBoost()D", at = @At("HEAD"), cancellable = true, require = 1)
    private void exile$noBooster(CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(0.0);
    }

    @Inject(method = "isUsable", at = @At("RETURN"), cancellable = true, require = 1)
    private void exile$checkSurface(@Coerce Object context, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && !((HoverContext) context).exile$canUseBuilderPack()) cir.setReturnValue(false);
    }

    // After the collision check succeeds, skip FlightLib's integer scan of stationary blocks only.
    @Inject(method = "heightAboveGroundLimit", at = @At("RETURN"), cancellable = true, require = 1)
    private void exile$useDeck(@Coerce Object context, CallbackInfoReturnable<Integer> cir) {
        if (((HoverContext) context).exile$room() > 0 && Integer.valueOf(HoverContext.LIMIT).equals(cir.getReturnValue()))
            cir.setReturnValue(null);
    }

    @Inject(method = "verticalSpeed", at = @At("RETURN"), cancellable = true, require = 1)
    private void exile$easeOff(@Coerce Object context, CallbackInfoReturnable<Double> cir) {
        HoverContext check = (HoverContext) context;
        if (check.exile$room() > 0 && !check.exile$descending())
            cir.setReturnValue(HoverContext.speed(cir.getReturnValueD(), check.exile$room()));
    }
}
