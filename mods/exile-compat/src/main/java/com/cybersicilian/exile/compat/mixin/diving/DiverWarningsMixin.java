package com.cybersicilian.exile.compat.mixin.diving;

import com.maxenonyme.createsubmarine.submarine.config.SubmarineConfig;
import com.maxenonyme.createsubmarine.submarine.system.DiverPressure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DiverPressure.class, remap = false)
public abstract class DiverWarningsMixin {
    // Deep Seas 3.4.8 sends both pressure thoughts and suit depths before consulting its damage switch.
    // At this call we are already on the server, after the spectator and five-tick checks.
    @Inject(method = "onPlayerTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;isInWater()Z"), cancellable = true, require = 1)
    private static void exile$matchDiverSetting(CallbackInfo ci) {
        if (!SubmarineConfig.diverPressure()) ci.cancel();
    }
}
