package com.cybersicilian.exile_core.mixin.perf;

import com.cybersicilian.exile_core.client.perf.FrameStrips;
import com.cybersicilian.exile_core.client.perf.ShelfStitcher;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.Stitcher;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import java.util.List;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Wrap the final sprite loader after the existing profile-specific policies. */
@Mixin(value = SpriteLoader.class, priority = 900)
abstract class ReloadAtlasMixin {
    @Shadow @Final private ResourceLocation location;

    @Unique
    private boolean exile$resizeOnReload() {
        if (!Boolean.getBoolean("exilecraft.optimize.shrinkAtlas") || Boolean.getBoolean("exilecraft.fullAtlas")
                || !location.getNamespace().equals("minecraft")) return false;
        return switch (location.getPath()) {
            case "textures/atlas/blocks.png", "textures/atlas/particles.png", "textures/atlas/gui.png",
                    "textures/atlas/paintings.png", "textures/atlas/mob_effects.png" -> true;
            default -> false;
        };
    }

    @Shadow @Final private int maxSupportedTextureSize;
    @Shadow @Final private int minWidth;
    @Shadow @Final private int minHeight;

    @ModifyVariable(method = "stitch", at = @At("STORE"), ordinal = 0, require = 1, allow = 1)
    private Stitcher<SpriteContents> exile$shelves(Stitcher<SpriteContents> original, List<SpriteContents> sprites, int mip) {
        if (mip != 0 || !Boolean.getBoolean("exilecraft.optimize.smallAtlases") || Boolean.getBoolean("exilecraft.fullAtlas")
                || original.getClass() != Stitcher.class || !location.getNamespace().equals("minecraft")) return original;
        boolean shrink = exile$resizeOnReload();
        return switch (location.getPath()) {
            case "textures/atlas/particles.png", "textures/atlas/gui.png", "textures/atlas/paintings.png",
                    "textures/atlas/mob_effects.png" -> new ShelfStitcher<>(maxSupportedTextureSize,
                            shrink ? 0 : minWidth, shrink ? 0 : minHeight);
            default -> original;
        };
    }

    // Drop only the previous allocation floor. Stitcher still determines the full mip-aligned size.
    @ModifyExpressionValue(method = "stitch", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/renderer/texture/SpriteLoader;minWidth:I"), require = 1, allow = 1)
    private int exile$widthFloor(int old) { return exile$resizeOnReload() ? 0 : old; }

    @ModifyExpressionValue(method = "stitch", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/renderer/texture/SpriteLoader;minHeight:I"), require = 1, allow = 1)
    private int exile$heightFloor(int old) { return exile$resizeOnReload() ? 0 : old; }

    @ModifyExpressionValue(method = "loadAndStitch(Lnet/minecraft/server/packs/resources/ResourceManager;"
            + "Lnet/minecraft/resources/ResourceLocation;ILjava/util/concurrent/Executor;Ljava/util/Collection;)"
            + "Ljava/util/concurrent/CompletableFuture;", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/atlas/SpriteResourceLoader;create(Ljava/util/Collection;)Lnet/minecraft/client/renderer/texture/atlas/SpriteResourceLoader;"),
            require = 1, allow = 1)
    private SpriteResourceLoader exile$frames(SpriteResourceLoader source, ResourceManager manager) {
        if (!Boolean.getBoolean("exilecraft.optimize.frameStrips") || Boolean.getBoolean("exilecraft.fullAtlas")
                || !location.getNamespace().equals("minecraft") || !location.getPath().equals("textures/atlas/blocks.png"))
            return source;
        return new FrameStrips(source, manager);
    }
}
