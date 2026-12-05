package com.cybersicilian.exile_core.mixin.dusk;

import com.cybersicilian.exile_core.ui.client.dusk.DuskTextures;
import com.mojang.blaze3d.platform.NativeImage;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every screen's texture is inked dusk as it is read ({@code ui/client/dusk}). */
@Mixin(targets = "net.minecraft.client.renderer.texture.SimpleTexture$TextureImage")
public abstract class SimpleTextureInkMixin {
    @Shadow @Final @Nullable private NativeImage image;

    @Inject(method = "load", at = @At("RETURN"))
    private static void exile$dusk(ResourceManager packs, ResourceLocation id, CallbackInfoReturnable<?> cir) {
        NativeImage read = ((SimpleTextureInkMixin) cir.getReturnValue()).image;
        if (read != null) DuskTextures.texture(packs, id, read);
    }
}
