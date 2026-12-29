package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.client.perf.SizedAudio;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SoundBufferLibrary.class)
abstract class SizeAudioMixin {
    @Shadow @Final private ResourceProvider resourceManager;

    @WrapOperation(method = "lambda$getCompleteBuffer$0", require = 1, allow = 1,
            at = @At(value = "NEW", target = "(Ljava/io/InputStream;)Lnet/minecraft/client/sounds/JOrbisAudioStream;"))
    private JOrbisAudioStream exile$size(InputStream input, Operation<JOrbisAudioStream> original,
                                         ResourceLocation id) throws IOException {
        int size = SizedAudio.capacity(id, input, resourceManager);
        return size == 0 ? original.call(input) : new SizedAudio(input, size);
    }
}
