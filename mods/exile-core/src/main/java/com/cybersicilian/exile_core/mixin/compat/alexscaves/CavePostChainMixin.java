package com.cybersicilian.exile_core.mixin.compat.alexscaves;

import com.cybersicilian.exile_core.client.perf.CavePostChain;
import com.mojang.blaze3d.pipeline.RenderTarget;
import java.io.IOException;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "com.github.alexmodguy.alexscaves.citadel.client.shader.PostEffectRegistry", remap = false)
abstract class CavePostChainMixin {
    @Redirect(method = "onInitializeOutline", require = 1, allow = 1,
            at = @At(value = "NEW", target = "net/minecraft/client/renderer/PostChain"))
    private static PostChain exile$buffers(TextureManager textures, ResourceProvider resources,
                                            RenderTarget main, ResourceLocation id) throws IOException {
        return CavePostChain.create(textures, resources, main, id, Boolean.getBoolean("exilecraft.optimize.caveEffects"));
    }
}
