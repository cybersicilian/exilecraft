package org.thecelestialworkshop.celestisynth.mixin;

import org.thecelestialworkshop.celestisynth.client.renderers.misc.tooltips.CSTooltipRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CreativeModeInventoryScreen.class)
public class CreativeModeInventoryScreenMixin {

    @Inject(method = "mouseScrolled", at = @At("HEAD"))
    private void celestisynth$mouseScrolled(double pMouseX, double pMouseY, double pScrollX, double pScrollY, CallbackInfoReturnable<Boolean> cir) {
        if (Minecraft.getInstance().player != null) {
            CSTooltipRenderer.manageTooltipScrolling(pScrollY);
        }
    }

    @Inject(method = "keyPressed", at = @At("HEAD"))
    private void celestisynth$keyPressed(int pKeyCode, int pScanCode, int pModifiers, CallbackInfoReturnable<Boolean> cir) {
        if (Minecraft.getInstance().player != null) {
            CSTooltipRenderer.manageKeyPress(pKeyCode);
        }
    }
}
