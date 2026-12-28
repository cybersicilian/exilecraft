package com.cybersicilian.exile_core.mixin.compat.decocraft;

import com.cybersicilian.exile_core.client.perf.DecoModelFields;
import com.google.gson.GsonBuilder;
import com.llamalad7.mixinextras.injector.ModifyReceiver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Skip editor image text before Gson materializes the permanent Decocraft model cache (#3709). */
@Pseudo
@Mixin(targets = "com.razz.decocraft.models.bbmodel.BBModelLoader", remap = false)
abstract class CompactTextureSourceMixin {
    @ModifyReceiver(method = "<clinit>", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Lcom/google/gson/GsonBuilder;create()Lcom/google/gson/Gson;"))
    private static GsonBuilder exile$skipEditorImages(GsonBuilder builder) {
        return builder.addDeserializationExclusionStrategy(DecoModelFields.INSTANCE);
    }
}
