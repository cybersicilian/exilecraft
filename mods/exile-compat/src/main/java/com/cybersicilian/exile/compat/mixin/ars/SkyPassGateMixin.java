package com.cybersicilian.exile.compat.mixin.ars;

import com.cybersicilian.exile.compat.ars.SkyDepth;
import com.cybersicilian.exile.compat.ars.SkyWeaveSky;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ars Nouveau's second sky pass runs only while a Sky Weave is being drawn ({@link SkyWeaveSky}, #1393). */
@Pseudo
@Mixin(targets = "com.hollingsworth.arsnouveau.client.SkyTextureHandler", remap = false)
public abstract class SkyPassGateMixin {
    @ModifyExpressionValue(method = "setupRenderTarget(II)V", require = 0, allow = 1,
            at = @At(value = "NEW", target = "(IIZZ)Lcom/mojang/blaze3d/pipeline/TextureTarget;"))
    private static TextureTarget exile_compat$trackSky(TextureTarget target) {
        return SkyDepth.track(target);
    }

    @Inject(method = "renderSky", remap = false, at = @At("HEAD"), cancellable = true)
    private static void exile_compat$onlyForSkyWeave(RenderLevelStageEvent event, CallbackInfo ci) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        boolean draw = SkyWeaveSky.wanted();
        SkyDepth.beforeSky(draw);
        if (!draw) ci.cancel();
    }
}
