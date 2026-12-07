package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.ui.client.MenuBackdrop;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Out-of-game menus draw the pack's title art ({@link MenuBackdrop}) where vanilla draws its panorama. */
@Mixin(Screen.class)
public abstract class MenuBackdropMixin {
    @Shadow public int width;
    @Shadow public int height;

    @Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true)
    private void exile$backdrop(GuiGraphics g, float partialTick, CallbackInfo ci) {
        MenuBackdrop.draw(g, width, height);
        ci.cancel();
    }
}
