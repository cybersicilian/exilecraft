package com.cybersicilian.exile_core.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's effect list is not drawn beside an inventory: the buff tray ({@code ui/client/BuffTray}) shows them. The
 * call is left out, not the method emptied, so EMI's row over the tabs, which it draws from inside, goes with it
 * whatever its {@code effect-location} says.
 */
@Mixin(EffectRenderingInventoryScreen.class)
public abstract class EffectsInTrayMixin {
    @WrapWithCondition(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/EffectRenderingInventoryScreen;renderEffects(Lnet/minecraft/client/gui/GuiGraphics;II)V"))
    private boolean exile$inTheTray(EffectRenderingInventoryScreen<?> screen, GuiGraphics g, int mouseX, int mouseY) {
        return false;
    }
}
