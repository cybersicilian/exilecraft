package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.client.perf.SessionSounds;
import com.mojang.blaze3d.audio.SoundBuffer;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundBufferLibrary.class)
abstract class AudioCacheMixin implements SessionSounds.Cache {
    @Shadow @Final private Map<ResourceLocation, CompletableFuture<SoundBuffer>> cache;
    @Unique private final SessionSounds exile$session = new SessionSounds();
    @Shadow @Final private ResourceProvider resourceManager;

    @Inject(method = "preload", at = @At("HEAD"), require = 1, allow = 1)
    private void exile$remember(Collection<Sound> sounds, CallbackInfoReturnable<CompletableFuture<?>> cir) {
        exile$session.preload(sounds);
    }

    @Inject(method = "clear", at = @At("RETURN"), require = 1, allow = 1)
    private void exile$reset(CallbackInfo ci) {
        exile$session.clear();
    }

    @Override public void exile$releaseSounds(Object level) {
        exile$session.release(level, cache, resourceManager);
    }
}
