package com.cybersicilian.exile.compat.mixin.hypertube;

import com.cybersicilian.exile.compat.travel.LocalTubeSpeed;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "com.pedrorok.hypertube.core.travel.TravelManager", remap = false)
public abstract class TubeEntranceMixin {
    // Apply after rapid re-entry adds the previous exit speed, before the mover and packet take copies.
    @ModifyVariable(method = "tryStartTravel", at = @At(value = "NEW",
            target = "com/pedrorok/hypertube/core/travel/TravelPathData"), argsOnly = true, ordinal = 0, require = 1)
    private static float exile$localEntry(float speed) {
        return LocalTubeSpeed.limit(speed);
    }
}
