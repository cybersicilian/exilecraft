package com.cybersicilian.exile_core.mixin.compat.perception.client;

import com.cybersicilian.exile_core.skills.Bravery;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Perception's shake (loud sounds), softer for everyone and softer again with Bravery; it has no strength setting. */
@Mixin(targets = "it.hurts.octostudios.perception.common.modules.shake.Shake")
abstract class ShakeStrengthMixin {
    private static float exile$scale() { return Bravery.ClientState.PERCEPTION * Bravery.ClientState.left(); }

    @ModifyReturnValue(method = {"getShakeRotation", "getShakeOffset"}, require = 0, at = @At("RETURN"))
    private Vector3f exile$soften(Vector3f shake) { return new Vector3f(shake).mul(exile$scale()); }

    @ModifyReturnValue(method = "getShakeFOV", require = 0, at = @At("RETURN"))
    private float exile$softenFov(float shake) { return shake * exile$scale(); }
}
