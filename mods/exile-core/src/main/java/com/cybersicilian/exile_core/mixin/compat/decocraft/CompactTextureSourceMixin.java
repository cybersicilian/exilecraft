package com.cybersicilian.exile_core.mixin.compat.decocraft;

import com.cybersicilian.exile_core.client.optional.DecoFaces;
import com.cybersicilian.exile_core.client.perf.DecoModelFields;
import com.google.gson.GsonBuilder;
import com.llamalad7.mixinextras.injector.ModifyReceiver;
import com.razz.decocraft.models.bbmodel.BBModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Skip editor image text before Gson materializes the permanent Decocraft model cache (#3709). */
@Pseudo
@Mixin(targets = "com.razz.decocraft.models.bbmodel.BBModelLoader", remap = false)
abstract class CompactTextureSourceMixin {
    @ModifyReceiver(method = "<clinit>", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Lcom/google/gson/GsonBuilder;create()Lcom/google/gson/Gson;"))
    private static GsonBuilder exile$skipEditorImages(GsonBuilder builder) {
        return builder.addDeserializationExclusionStrategy(DecoModelFields.INSTANCE);
    }

    // ModuleBlocks loads bundled models through the stream overload. Keep the separate
    // resource-manager Reader and JSON paths unchanged for custom models.
    @Inject(method = "loadModel(Ljava/io/InputStream;)Lcom/razz/decocraft/models/bbmodel/BBModel;",
            at = @At("RETURN"), require = 0)
    private void exile$compactFaces(CallbackInfoReturnable<BBModel> result) {
        DecoFaces.compact(result.getReturnValue());
    }
}
