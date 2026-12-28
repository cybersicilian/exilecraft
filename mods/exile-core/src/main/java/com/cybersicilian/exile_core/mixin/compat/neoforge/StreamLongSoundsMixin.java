package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.client.perf.LongSounds;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SoundEngine.class)
abstract class StreamLongSoundsMixin {
    // First call decides decoding and loop handling. Leave the second (channel quota) untouched.
    // Both pools create the same Channel. Never compete for the limited vanilla music slots.
    @ModifyExpressionValue(method = "play", require = 1, allow = 1, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/resources/sounds/Sound;shouldStream()Z"))
    private boolean exile$streamLong(boolean stream, @Local Sound sound) {
        return stream || (sound.getClass() == Sound.class && !sound.shouldPreload()
                && LongSounds.candidate(sound.getLocation())
                && LongSounds.bundled(sound, Minecraft.getInstance().getResourceManager()));
    }
}
