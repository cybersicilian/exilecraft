package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.client.sky.CloudDeck;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client: in the overworld the cloud layer's underside ({@link CloudDeck}) and WS&amp;T's storm clouds are the sky's
 * clouds, so vanilla's (or Sodium's) cloud pass doesn't draw a third layer at 192 (Ian, 2026-12-07: Better Clouds cut,
 * #2668). At the head, ahead of NeoForge's effects hook and Sodium's own inject at {@code getCloudHeight}. Other
 * levels keep their clouds, the Welkin's as its cloud sea's tops.
 */
@Mixin(LevelRenderer.class)
public abstract class OwnCloudsMixin {
    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void exileWilderness$ownClouds(PoseStack poseStack, Matrix4f frustum, Matrix4f projection, float partialTick,
            double camX, double camY, double camZ, CallbackInfo ci) {
        if (CloudDeck.ownsClouds(Minecraft.getInstance().level)) {
            ci.cancel();
        }
    }
}
