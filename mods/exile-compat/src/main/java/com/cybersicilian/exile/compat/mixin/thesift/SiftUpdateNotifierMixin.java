package com.cybersicilian.exile.compat.mixin.thesift;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No update check (#3069): it calls Modrinth and posts a "[The Sift]" chat line, and players never see mod names. */
@Pseudo
@Mixin(targets = "mielon.thesift.client.update.SiftUpdateNotifier", remap = false)
public abstract class SiftUpdateNotifierMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, remap = false, require = 0, expect = 0)
    private void exile_compat$noCheck(Minecraft minecraft, CallbackInfo ci) {
        ci.cancel();
    }
}
