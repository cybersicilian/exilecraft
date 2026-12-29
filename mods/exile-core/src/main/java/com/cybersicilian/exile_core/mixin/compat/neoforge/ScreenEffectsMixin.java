package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.client.perf.CavePostChain;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import java.io.IOException;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Both owners resize their private chain immediately. Other owners can use the same resource names. */
@Mixin({GameRenderer.class, LevelRenderer.class})
abstract class ScreenEffectsMixin {
    @WrapOperation(method = {"loadBlurEffect", "initOutline"},
            at = @At(value = "NEW", target = "net/minecraft/client/renderer/PostChain"), require = 1, allow = 1)
    private PostChain exile$screenEffect(TextureManager textures, ResourceProvider resources, RenderTarget main,
            ResourceLocation id, Operation<PostChain> original) throws IOException {
        var chain = CavePostChain.Eager.screenEffect(textures, resources, main, id);
        return chain != null ? chain : original.call(textures, resources, main, id);
    }
}
