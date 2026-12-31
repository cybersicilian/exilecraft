package com.cybersicilian.exile_core.mixin.compat.oritech;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Match NeoForge's produceEnergy: first round the water demand to mB, then cap by available water.
 * This changes only the boiler preview. Its translation converts the displayed flow to mB/s. */
@Pseudo
@Mixin(targets = "rearth.oritech.client.ui.UpgradableOritechScreen", remap = false)
abstract class BoilerRateMixin {
    @ModifyArg(method = "tickExtra", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(DD)D"), index = 0)
    private double exile$waterDemand(double nominal) {
        return Math.round((float) nominal * 0.05f);
    }
}
