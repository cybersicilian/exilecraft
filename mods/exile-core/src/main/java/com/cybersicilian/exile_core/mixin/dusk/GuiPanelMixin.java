package com.cybersicilian.exile_core.mixin.dusk;

import com.cybersicilian.exile_core.ui.client.dusk.DuskText;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Which panel a screen is writing on: {@link DuskText}. */
@Mixin(GuiGraphics.class)
public abstract class GuiPanelMixin {
    @Inject(method = "innerBlit(Lnet/minecraft/resources/ResourceLocation;IIIIIFFFF)V", at = @At("HEAD"))
    private void exile$drawn(ResourceLocation id, int x1, int x2, int y1, int y2, int z, float u0, float u1, float v0, float v1, CallbackInfo ci) {
        DuskText.drawn(id, x2 - x1, y2 - y1);
    }

    @Inject(method = "blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIII)V", at = @At("TAIL"))
    private void exile$drawnSprite(ResourceLocation id, int x, int y, int z, int w, int h, CallbackInfo ci) {
        DuskText.drawn(id, w, h);
    }

    @Inject(method = "fill(Lnet/minecraft/client/renderer/RenderType;IIIIII)V", at = @At("HEAD"))
    private void exile$filled(RenderType type, int x1, int y1, int x2, int y2, int z, int colour, CallbackInfo ci) {
        DuskText.filled(Math.abs(x2 - x1), Math.abs(y2 - y1), colour);
    }
}
