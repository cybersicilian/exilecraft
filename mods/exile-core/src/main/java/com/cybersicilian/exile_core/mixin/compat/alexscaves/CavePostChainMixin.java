package com.cybersicilian.exile_core.mixin.compat.alexscaves;

import com.cybersicilian.exile_core.client.perf.CavePostChain;
import com.cybersicilian.exile_core.client.perf.CaveOutput;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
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
                                            RenderTarget main, ResourceLocation id,
            @Share("exile$reserve") LocalRef<CaveOutput.Batch> reserve) throws IOException {
        var chain = CavePostChain.create(textures, resources, main, id, Boolean.getBoolean("exilecraft.optimize.caveEffects"));
        if (chain instanceof CavePostChain.Eager && chain.getTempTarget("final") instanceof CaveOutput output) {
            if (reserve.get() == null) reserve.set(new CaveOutput.Batch());
            output.join(reserve.get());
        }
        return chain;
    }
}
