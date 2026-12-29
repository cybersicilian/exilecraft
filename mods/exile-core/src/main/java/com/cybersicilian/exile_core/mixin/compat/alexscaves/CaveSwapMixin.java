package com.cybersicilian.exile_core.mixin.compat.alexscaves;

import com.cybersicilian.exile_core.client.perf.CavePostChain;
import com.cybersicilian.exile_core.client.perf.CaveOutput;
import com.cybersicilian.exile_core.client.perf.CaveSwapTarget;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraft.client.renderer.PostChain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** PostPass draws with GL_ALWAYS. Only final receives scene depth. PostChain still calls
 * enableStencil when the main target has a stencil mask, including under Exile Portals. */
@Mixin(PostChain.class)
abstract class CaveSwapMixin {
    // Keep PostChain's projection and pass updates, even when only GUI scale changed.
    @WrapOperation(method = "resize", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;resize(IIZ)V"), require = 1, allow = 1)
    private void exile$resize(RenderTarget target, int w, int h, boolean clear, Operation<Void> original) {
        if (target instanceof CaveOutput output) {
            if (output.hold(w, h) || output.reset(w, h, clear)) return;
        }
        if ((Object)this instanceof CavePostChain.Eager chain
                && (target == chain.getTempTarget("swap") || target == chain.getTempTarget("final"))
                && CaveSwapTarget.resetIfUnchanged(target, w, h, clear)) return;
        original.call(target, w, h, clear);
    }

    @WrapOperation(method = "addTempTarget", at = @At(value = "NEW",
            target = "(IIZZ)Lcom/mojang/blaze3d/pipeline/TextureTarget;"), require = 1, allow = 1)
    private TextureTarget exile$swapTarget(int w, int h, boolean depth, boolean clear,
            Operation<TextureTarget> original, String name, int targetWidth, int targetHeight) {
        // The registry always resizes these chains before publishing them. Shrink just
        // the constructor arguments, so PostChain still registers both for full-size
        // resize and updates every pass before the registry exposes the final target.
        if (depth && (Object)this instanceof CavePostChain.Eager chain && chain.loadingTargets()) {
            if ("swap".equals(name)) return new CaveSwapTarget(1, 1, clear);
            if ("final".equals(name) && chain.getName().startsWith("alexscaves:")
                    && CaveOutput.enabled()) return new CaveOutput();
            if ("final".equals(name)) return original.call(1, 1, true, clear);
        }
        if (depth && "swap".equals(name) && (Object)this instanceof CavePostChain)
            return new CaveSwapTarget(w, h, clear);
        return original.call(w, h, depth, clear);
    }
}
