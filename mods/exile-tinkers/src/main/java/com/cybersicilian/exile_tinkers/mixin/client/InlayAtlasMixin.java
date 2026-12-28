package com.cybersicilian.exile_tinkers.mixin.client;

import com.cybersicilian.exile_tinkers.assembly.client.InlayAtlas;
import java.util.List;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(SpriteLoader.class)
abstract class InlayAtlasMixin {
    @Shadow @Final private ResourceLocation location;

    @ModifyVariable(method = "stitch", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1)
    private List<SpriteContents> exile$deferWornInlays(List<SpriteContents> sprites) {
        return InlayAtlas.prepare(location, sprites);
    }
}
