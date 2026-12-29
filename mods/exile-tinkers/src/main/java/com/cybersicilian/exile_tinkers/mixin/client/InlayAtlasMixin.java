package com.cybersicilian.exile_tinkers.mixin.client;

import com.cybersicilian.exile_tinkers.assembly.client.InlayAtlas;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.function.Function;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(SpriteLoader.class)
abstract class InlayAtlasMixin {
    @Shadow @Final private ResourceLocation location;

    @ModifyArg(method = "loadAndStitch(Lnet/minecraft/server/packs/resources/ResourceManager;"
            + "Lnet/minecraft/resources/ResourceLocation;ILjava/util/concurrent/Executor;Ljava/util/Collection;)"
            + "Ljava/util/concurrent/CompletableFuture;", at = @At(value = "INVOKE",
            target = "Ljava/util/concurrent/CompletableFuture;thenCompose(Ljava/util/function/Function;)Ljava/util/concurrent/CompletableFuture;"),
            index = 0, require = 1, allow = 1)
    private Function<List<Function<SpriteResourceLoader, SpriteContents>>, CompletionStage<List<SpriteContents>>>
            exile$deferWornInlays(Function<List<Function<SpriteResourceLoader, SpriteContents>>,
                    CompletionStage<List<SpriteContents>>> run) {
        return InlayAtlas.enabled(location) ? factories -> InlayAtlas.load(factories, run) : run;
    }
}
