package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.client.perf.SessionSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SoundEngine.class)
abstract class AudioExitMixin {
    @Shadow @Final private SoundBufferLibrary soundBuffers;

    @Inject(method = "stopAll", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/sounds/ChannelAccess;clear()V", shift = At.Shift.AFTER))
    private void exile$afterChannelRelease(CallbackInfo ci) {
        var mc = Minecraft.getInstance();
        if (mc instanceof SessionSounds.Exit exit) SessionSounds.afterStop(mc.isSameThread(), exit, soundBuffers);
    }
}
