package com.cybersicilian.exile_core.mixin.compat.lodestone;

import com.cybersicilian.exile_core.client.perf.SceneDepthTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Lodestone 1.8.2 reads only the depth texture. SceneDiffuseBuffer comes from the main target. */
@Mixin(targets = "team.lodestar.lodestone.handlers.LodestoneRenderHandler", remap = false)
abstract class SceneDepthMixin {
    @Redirect(method = "setupDepthBuffer", require = 1, allow = 1,
            at = @At(value = "NEW", target = "(IIZZ)Lcom/mojang/blaze3d/pipeline/TextureTarget;"))
    private static TextureTarget exile$sceneDepth(int width, int height, boolean depth, boolean clearError) {
        return depth ? new SceneDepthTarget(clearError) : new TextureTarget(width, height, false, clearError);
    }
}
