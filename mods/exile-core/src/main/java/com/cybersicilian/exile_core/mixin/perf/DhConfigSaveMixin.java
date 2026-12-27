package com.cybersicilian.exile_core.mixin.perf;

import com.seibel.distanthorizons.core.config.types.ConfigEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * DH 3.4.1 can set its generator plan before the config loader assigns names. Saving that unnamed
 * entry writes just a "null" key over the file, losing the player's settings and the pack's limits.
 * Keep the in-memory update. Once named, entries save as usual, including the initial defaults.
 */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.config.types.ConfigEntry", remap = false)
abstract class DhConfigSaveMixin {
    @Inject(method = "save()V", at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$saveNamedSettings(CallbackInfo ci) {
        if (((ConfigEntry<?>) (Object) this).getName() == null) ci.cancel();
    }
}
