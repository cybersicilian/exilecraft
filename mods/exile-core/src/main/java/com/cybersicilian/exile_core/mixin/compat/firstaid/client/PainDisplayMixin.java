package com.cybersicilian.exile_core.mixin.compat.firstaid.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * First Aid New's pain shader (blur), red edge and wash, and the medicines' colour shader at 30% of what it ships, the
 * adrenaline display's share. First Aid only turns them on or off. Wounds aren't fear, so Bravery leaves them.
 */
@Mixin(targets = "ichttt.mods.firstaid.client.PainVisualEffectsController")
abstract class PainDisplayMixin {
    @Unique private static final float EXILE$SHARE = 0.3F;

    /** The pain blur's peak; adrenaline's own blur is another figure and is already softened. */
    @ModifyExpressionValue(method = "updateBlurStrength", require = 0,
            at = @At(value = "CONSTANT", args = "floatValue=0.18"))
    private float exile$blur(float peak) { return peak * EXILE$SHARE; }

    @ModifyArg(method = "renderOverlay", index = 3, require = 0, at = @At(value = "INVOKE",
            target = "Lichttt/mods/firstaid/client/PainVisualEffectsController;renderRedPulseVignette(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
    private float exile$redEdge(float intensity) { return intensity * EXILE$SHARE; }

    /** Morphine's saturation comes in six baked steps, so the strength that picks the step is what softens. */
    @ModifyArg(method = "updateEffect", index = 0, require = 0, at = @At(value = "INVOKE",
            target = "Lichttt/mods/firstaid/client/PainVisualEffectsController;resolveSatTier(F)I"))
    private float exile$medicine(float strength) { return strength * EXILE$SHARE; }
}
