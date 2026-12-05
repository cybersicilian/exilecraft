package com.cybersicilian.exile_core.mixin.dusk;

import com.cybersicilian.exile_core.ui.client.dusk.DuskCard;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tooltips are cards: {@link DuskCard}. */
@Mixin(TooltipRenderUtil.class)
public abstract class TooltipFrameMixin {
    @Inject(method = "renderTooltipBackground(Lnet/minecraft/client/gui/GuiGraphics;IIIIIIIII)V", at = @At("HEAD"), cancellable = true)
    private static void exile$card(GuiGraphics g, int x, int y, int w, int h, int z, int top, int bottom, int lineTop, int lineBottom,
            CallbackInfo ci) {
        if (DuskCard.frame(g, x, y, w, h, z, top, bottom, lineTop, lineBottom)) ci.cancel();
    }
}
