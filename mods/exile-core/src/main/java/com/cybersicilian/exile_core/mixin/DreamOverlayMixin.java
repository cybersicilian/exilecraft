package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.scene.client.DreamView;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
abstract class DreamOverlayMixin {
    @Inject(method = "renderSleepOverlay", at = @At("HEAD"), cancellable = true)
    private void exile$clearView(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        if (DreamView.active()) ci.cancel();
    }
}
