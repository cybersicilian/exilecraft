package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.client.perf.StandaloneBc7;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SimpleTexture.class, remap = false)
abstract class StandaloneBc7Mixin {
    @Shadow @Final protected ResourceLocation location;

    @WrapOperation(method = "load", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/SimpleTexture;doLoad(Lcom/mojang/blaze3d/platform/NativeImage;ZZ)V"))
    private void exile$compress(SimpleTexture self, NativeImage pixels, boolean blur, boolean clamp,
                                Operation<Void> original, @Local(argsOnly = true) ResourceManager assets) {
        if (self.getClass() == SimpleTexture.class
                && StandaloneBc7.upload(assets,location,self.getId(),pixels,blur,clamp)) {
            pixels.close();
        } else original.call(self,pixels,blur,clamp);
    }
}
