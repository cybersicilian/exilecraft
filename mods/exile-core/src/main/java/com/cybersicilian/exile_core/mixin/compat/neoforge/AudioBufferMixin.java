package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.client.perf.SessionSounds;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.audio.SoundBuffer;
import java.util.OptionalInt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SoundBuffer.class)
abstract class AudioBufferMixin implements SessionSounds.Upload {
    @Shadow private boolean hasAlBuffer;
    @Unique private boolean exile$recent;

    @ModifyReturnValue(method = "getAlBuffer", at = @At("RETURN"), require = 1)
    private OptionalInt exile$attached(OptionalInt buffer) {
        if (buffer.isPresent()) exile$recent = true;
        return buffer;
    }

    @Override public boolean exile$uploaded() {
        return hasAlBuffer;
    }

    // SoundEngine joins the sound thread before visiting the cache at disconnect.
    @Override public boolean exile$takeUsage() {
        boolean used = exile$recent;
        exile$recent = false;
        return used;
    }
}
