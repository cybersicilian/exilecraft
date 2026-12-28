package com.cybersicilian.exile_core.mixin.perf;

import com.cybersicilian.exile_core.client.perf.AtlasRows;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Only rescale insertion bounds. Never change a sprite's own coordinates. */
@Pseudo
@Mixin(targets = {"net.fabricmc.fabric.impl.renderer.SpriteFinderImpl$Node",
        "appeng.thirdparty.fabric.SpriteFinderImpl$Node", "guideme.scene.export.SpriteFinder$Node"}, remap = false)
abstract class FinderNodeRowsMixin {
    @ModifyExpressionValue(method = "add", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;getV0()F"),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;getV1()F")
    }, require = 2)
    private float exile$normalizeV(float edge, TextureAtlasSprite sprite) {
        return edge * AtlasRows.indexScale(sprite);
    }
}
