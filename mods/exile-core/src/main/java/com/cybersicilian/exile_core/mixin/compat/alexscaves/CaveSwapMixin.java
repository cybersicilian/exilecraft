package com.cybersicilian.exile_core.mixin.compat.alexscaves;

import com.cybersicilian.exile_core.client.perf.CavePostChain;
import com.cybersicilian.exile_core.client.perf.CaveSwapTarget;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraft.client.renderer.PostChain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** PostPass draws with GL_ALWAYS. Only final receives scene depth. PostChain still calls
 * enableStencil when the main target has a stencil mask, including under Exile Portals. */
@Mixin(PostChain.class)
abstract class CaveSwapMixin {
    @WrapOperation(method = "addTempTarget", at = @At(value = "NEW",
            target = "(IIZZ)Lcom/mojang/blaze3d/pipeline/TextureTarget;"), require = 1, allow = 1)
    private TextureTarget exile$swapTarget(int w, int h, boolean depth, boolean clear,
            Operation<TextureTarget> original, String name, int targetWidth, int targetHeight) {
        if (depth && "swap".equals(name)
                && ((Object)this instanceof CavePostChain || (Object)this instanceof CavePostChain.Eager))
            return new CaveSwapTarget(w, h, clear);
        return original.call(w, h, depth, clear);
    }
}
