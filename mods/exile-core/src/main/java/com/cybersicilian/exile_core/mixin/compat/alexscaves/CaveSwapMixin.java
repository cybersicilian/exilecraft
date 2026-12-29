package com.cybersicilian.exile_core.mixin.compat.alexscaves;

import com.cybersicilian.exile_core.client.perf.CavePostChain;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.PostChain;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Only the internal swap texture in the three pinned chains. PostPass clears it before
 * drawing with GL_ALWAYS. No pass samples its depth. The mod copies scene depth to final. */
@Mixin(PostChain.class)
abstract class CaveSwapMixin {
    @Shadow @Final private RenderTarget screenTarget;

    @ModifyArg(method = "addTempTarget", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/pipeline/TextureTarget;<init>(IIZZ)V"),
            index = 2, require = 1, allow = 1)
    private boolean exile$swapDepth(boolean depth, @Local(argsOnly = true) String name) {
        if (!"swap".equals(name) || screenTarget.isStencilEnabled()) return depth;
        return depth && !((Object)this instanceof CavePostChain || (Object)this instanceof CavePostChain.Eager);
    }
}
