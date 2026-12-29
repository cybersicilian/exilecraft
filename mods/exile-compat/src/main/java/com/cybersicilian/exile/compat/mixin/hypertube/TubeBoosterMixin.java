package com.cybersicilian.exile.compat.mixin.hypertube;

import com.cybersicilian.exile.compat.travel.LocalTubeSpeed;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.pedrorok.hypertube.blocks.HyperAcceleratorBlock", remap = false)
public abstract class TubeBoosterMixin {
    // Clamp once after addition or braking, before both the server mover and the speed change packet.
    @ModifyExpressionValue(method = "handleTravelPath", at = @At(value = "INVOKE",
            target = "Ljava/lang/Math;max(FF)F"), require = 1)
    private float exile$localBoost(float speed) {
        return LocalTubeSpeed.limit(speed);
    }
}
