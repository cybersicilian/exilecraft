package com.cybersicilian.exile_core.mixin.compat.seamless;

import com.cybersicilian.exile_core.client.perf.TransitionStorage.Blur;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Seamless Loading Screen 2.2.1 replaces its input on every shader reload without closing it. */
@Pseudo
@Mixin(targets = "com.minenash.seamless_loading_screen.ScreenshotLoader$BlurHelper", remap = false)
abstract class BlurInputMixin {
    @Shadow private RenderTarget input;

    @WrapOperation(method = "setup", require = 1, allow = 1, at = @At(value = "NEW",
            target = "(IIZZ)Lcom/mojang/blaze3d/pipeline/TextureTarget;"))
    private TextureTarget exile$reload(int w, int h, boolean depth, boolean clear, Operation<TextureTarget> original) {
        if (!depth && input == null) return new Blur(w, h, clear);
        if (!depth && input instanceof Blur blur) {
            blur.resize(w, h, clear);
            return blur;
        }
        return original.call(w, h, depth, clear);
    }

    @Inject(method = "use", at = @At("HEAD"), require = 1, allow = 1)
    private void exile$prepare(CallbackInfo ci) {
        if (input instanceof Blur blur) blur.prepare();
    }
}
