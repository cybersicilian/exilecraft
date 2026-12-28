package com.cybersicilian.exile_core.mixin.perf;

import com.cybersicilian.exile_core.client.perf.AtlasRows;
import java.util.Map;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Match the tree's vertical units even while old and new atlases coexist during reload. */
@Pseudo
@Mixin(targets = {"net.fabricmc.fabric.impl.renderer.SpriteFinderImpl",
        "appeng.thirdparty.fabric.SpriteFinderImpl", "guideme.scene.export.SpriteFinder"}, remap = false)
abstract class FinderRowsMixin {
    @Unique private float exile$verticalScale;

    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void exile$rememberScale(Map<ResourceLocation, TextureAtlasSprite> sprites, TextureAtlas atlas,
                                     CallbackInfo ci) {
        exile$verticalScale = sprites.isEmpty() ? 1 : AtlasRows.indexScale(sprites.values().iterator().next());
    }

    @ModifyVariable(method = "find(FF)Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;",
            at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 1)
    private float exile$indexV(float v) {
        return v * exile$verticalScale;
    }
}
