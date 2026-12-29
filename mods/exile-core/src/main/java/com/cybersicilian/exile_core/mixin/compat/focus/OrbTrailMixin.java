package com.cybersicilian.exile_core.mixin.compat.focus;

import com.cybersicilian.exile_core.hud.client.BossFocus;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "it.hurts.octostudios.perception.common.modules.trail.misc.wrapper.ExperienceOrbTrailWrapper", remap = false)
abstract class OrbTrailMixin {
    @ModifyReturnValue(method = "getTrailScale", at = @At("RETURN"), require = 1, allow = 1)
    private double exile$focus(double scale) {
        return BossFocus.experienceTrail(scale);
    }
}
