package com.cybersicilian.exile_core.mixin.perf;

import com.cybersicilian.exile_core.client.perf.SessionTextures;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Map;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TextureManager.class)
abstract class TextureOwnershipMixin implements SessionTextures.Owner {
    @Shadow @Final private Map<ResourceLocation, AbstractTexture> byPath;
    @Shadow @Final private ResourceManager resourceManager;
    @Shadow public abstract void release(ResourceLocation id);
    @Unique private final SessionTextures exile$session = Boolean.getBoolean("exilecraft.experiment.sessionTextures")
            ? new SessionTextures() : null;

    @ModifyExpressionValue(method = {"getTexture(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/texture/AbstractTexture;",
            "_bind"}, at = @At(value = "NEW", target = "net/minecraft/client/renderer/texture/SimpleTexture"), require = 2, allow = 2)
    private SimpleTexture exile$observeMiss(SimpleTexture texture, ResourceLocation id) {
        if (exile$session != null && RenderSystem.isOnRenderThread()) exile$session.observe(id, texture);
        return texture;
    }

    @Override public void exile$releaseSessionTextures() {
        if (exile$session != null) {
            int count = exile$session.retire(byPath, id -> SessionTextures.bundled(resourceManager, id), this::release);
            com.mojang.logging.LogUtils.getLogger().info("Released {} session textures on disconnect", count);
        }
    }
}
