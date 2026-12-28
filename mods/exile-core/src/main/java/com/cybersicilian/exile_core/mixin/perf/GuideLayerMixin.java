package com.cybersicilian.exile_core.mixin.perf;

import com.cybersicilian.exile_core.client.perf.GuideLayers;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Modonomicon 1.123.1 reads the same ID for the shader bind and the blit. Leave book data intact. */
@Pseudo
@Mixin(targets = "com.klikli_dev.modonomicon.client.gui.book.node.BookCategoryNodeScreen", remap = false)
abstract class GuideLayerMixin {
    @ModifyExpressionValue(method = "renderBackgroundParallaxLayer", require = 0,
            at = @At(value = "INVOKE", target = "Lcom/klikli_dev/modonomicon/book/BookCategoryBackgroundParallaxLayer;"
                    + "getBackground()Lnet/minecraft/resources/ResourceLocation;"))
    private ResourceLocation exile$guideLayer(ResourceLocation original) {
        return GuideLayers.resolve(original);
    }
}
