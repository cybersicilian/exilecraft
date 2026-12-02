package com.cybersicilian.exile_core.mixin.dusk;

import com.cybersicilian.exile_core.ui.client.dusk.DuskTextures;
import java.util.List;
import java.util.concurrent.Executor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The GUI atlas's sprites are inked dusk before they are stitched ({@code ui/client/dusk}). */
@Mixin(SpriteLoader.class)
public abstract class SpriteInkMixin {
    @Shadow @Final private ResourceLocation location;

    @Inject(method = "stitch", at = @At("HEAD"))
    private void exile$dusk(List<SpriteContents> contents, int mipLevel, Executor executor,
            CallbackInfoReturnable<SpriteLoader.Preparations> cir) {
        if (!location.getPath().equals("textures/atlas/gui.png")) return;
        for (SpriteContents sprite : contents) {
            DuskTextures.sprite(Minecraft.getInstance().getResourceManager(), sprite, sprite.getOriginalImage());
        }
    }
}
