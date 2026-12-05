package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.scene.client.Cinematics;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A frame that belongs to a cinematic ({@link Cinematics}) draws it and nothing else of the GUI. It runs before every
 * other mod's hook on the GUI (low priority number), because several draw around the layers, where cancelling layers
 * can't reach them.
 */
@Mixin(value = Gui.class, priority = 100)
abstract class CinematicScreenMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void exile$onlyTheCinematic(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        if (!Cinematics.framed()) return;
        RenderSystem.enableDepthTest();
        Cinematics.render(g, delta);
        RenderSystem.disableDepthTest();
        ci.cancel();
    }

    @Inject(method = "renderSavingIndicator", at = @At("HEAD"), cancellable = true)
    private void exile$noSavingIndicator(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        if (Cinematics.framed()) ci.cancel();
    }
}
