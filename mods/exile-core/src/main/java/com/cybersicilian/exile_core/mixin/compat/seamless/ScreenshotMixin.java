package com.cybersicilian.exile_core.mixin.compat.seamless;

import com.cybersicilian.exile_core.client.perf.TransitionStorage;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.minenash.seamless_loading_screen.ScreenshotLoader", remap = false)
abstract class ScreenshotMixin {
    @Shadow public static boolean inFade;
    @Shadow public static boolean replacebg;
    @Shadow public static boolean loaded;

    @WrapOperation(method = "setScreenshot()V", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/TextureManager;register(Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/client/renderer/texture/AbstractTexture;)V"))
    private static void exile$track(TextureManager manager, ResourceLocation key, AbstractTexture image,
                                    Operation<Void> original) {
        original.call(manager, key, image);
        if (!RenderSystem.isOnRenderThread() || image.getClass() != DynamicTexture.class) return;
        TransitionStorage.screenshot(() -> {
            if (inFade || replacebg) return false;
            if (manager.getTexture(key, null) == image) {
                manager.release(key);
                loaded = false;
            }
            return true;
        });
    }
}
