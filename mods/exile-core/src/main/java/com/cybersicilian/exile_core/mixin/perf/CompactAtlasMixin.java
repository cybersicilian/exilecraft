package com.cybersicilian.exile_core.mixin.perf;

import com.cybersicilian.exile_core.client.perf.CompactSprites;
import com.cybersicilian.exile_core.client.perf.PerfProfiles;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Only the block atlas, and only when the launcher has selected compact multiplayer. */
@Mixin(SpriteLoader.class)
abstract class CompactAtlasMixin {
    @Shadow @Final private ResourceLocation location;

    @ModifyExpressionValue(method = "loadAndStitch(Lnet/minecraft/server/packs/resources/ResourceManager;"
            + "Lnet/minecraft/resources/ResourceLocation;ILjava/util/concurrent/Executor;Ljava/util/Collection;)"
            + "Ljava/util/concurrent/CompletableFuture;", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/atlas/SpriteResourceLoader;create(Ljava/util/Collection;)Lnet/minecraft/client/renderer/texture/atlas/SpriteResourceLoader;"),
            require = 1, allow = 1)
    private SpriteResourceLoader exile$compactSprites(SpriteResourceLoader original) {
        return PerfProfiles.compact() && location.equals(TextureAtlas.LOCATION_BLOCKS)
                ? new CompactSprites(original, PerfProfiles.get().spriteBudget()) : original;
    }

    // The first resource load runs before the title screen can choose the graphics tier.
    @ModifyVariable(method = "stitch", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1)
    private int exile$firstMipLimit(int mipLevel) {
        return PerfProfiles.compact() && location.equals(TextureAtlas.LOCATION_BLOCKS)
                ? Math.min(mipLevel, PerfProfiles.get().compactProfile().mipmaps()) : mipLevel;
    }
}
