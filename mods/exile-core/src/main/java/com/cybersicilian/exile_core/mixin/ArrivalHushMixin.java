package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.client.ArrivalHush;
import com.cybersicilian.exile_core.client.EffectRows;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every toast offered while a character spawns in is dropped ({@link ArrivalHush}). */
@Mixin(ToastComponent.class)
abstract class ArrivalHushMixin {
    @Inject(method = "addToast", at = @At("HEAD"), cancellable = true)
    private void exile$hush(Toast toast, CallbackInfo ci) {
        if (ArrivalHush.hushed()) ci.cancel();
    }

    // Move the whole stack together so a kill advancement cannot run into the next toast.
    @Inject(method = "render", at = @At("HEAD"))
    private void exile$belowEffects(GuiGraphics graphics, CallbackInfo ci) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, EffectRows.clearance(Minecraft.getInstance()), 0);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void exile$restorePose(GuiGraphics graphics, CallbackInfo ci) {
        graphics.pose().popPose();
    }
}
