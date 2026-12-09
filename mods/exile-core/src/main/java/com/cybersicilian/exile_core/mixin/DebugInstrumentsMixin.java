package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.survey.client.InstrumentRoll;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** F3 in survival unrolls your instruments; the debug text is for creative and spectator (Ian, 2026-12-02). */
@Mixin(DebugScreenOverlay.class)
abstract class DebugInstrumentsMixin {
    @Inject(method = "toggleOverlay", at = @At("HEAD"), cancellable = true)
    private void exile$roll(CallbackInfo ci) {
        if (InstrumentRoll.survival()) {
            InstrumentRoll.toggle();
            ci.cancel();
        }
    }

    @Inject(method = "showDebugScreen", at = @At("HEAD"), cancellable = true)
    private void exile$noText(CallbackInfoReturnable<Boolean> cir) {
        if (InstrumentRoll.survival()) cir.setReturnValue(false);
    }
}
