package com.cybersicilian.exile_core.mixin.compat.firstaid.client;

import com.cybersicilian.exile_core.skills.Bravery;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Bravery's Clear Eyes: the pale edge stays, but the wash over the whole screen goes (the one fill beside the edges). */
@Mixin(targets = "ichttt.mods.firstaid.client.PainVisualEffectsController")
abstract class AdrenalineWashMixin {
    @WrapWithCondition(method = "renderSuppressionGrayRim", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;fill(IIIII)V"))
    private static boolean exile$clearEyes(GuiGraphics g, int x0, int y0, int x1, int y1, int colour) {
        return !Bravery.ClientState.has(Bravery.CLEAR_EYES);
    }
}
