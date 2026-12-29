package com.cybersicilian.exile_core.mixin.compat.focus;

import com.cybersicilian.exile_core.hud.client.BossFocus;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "team.creative.ambientsounds.sound.AmbientSound$SoundStream", remap = false)
abstract class AmbienceMixin {
    @ModifyReturnValue(method = "getVolume", at = @At("RETURN"), require = 1, allow = 1)
    private float exile$focus(float volume) {
        return BossFocus.ambience(volume);
    }
}
