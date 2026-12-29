package com.cybersicilian.exile_core.mixin.compat.alexscaves;

import com.cybersicilian.exile_core.client.perf.CavePostChain;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.PostChain;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.github.alexmodguy.alexscaves.citadel.client.shader.PostEffectRegistry$PostEffect", remap = false)
abstract class CaveTargetMixin {
    @Shadow @Final private PostChain postChain;

    @Inject(method = "getRenderTarget", at = @At("RETURN"), require = 1, allow = 1)
    private void exile$beforeDepthCopy(CallbackInfoReturnable<RenderTarget> cir) {
        if (postChain instanceof CavePostChain deferred) deferred.prepareForDraw();
        else if (cir.getReturnValue() instanceof CavePostChain.Output output)
            output.activate();
    }
}
