package com.cybersicilian.exile_core.mixin.compat.firstaid.client;

import com.cybersicilian.exile_core.skills.Bravery;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Bravery's Clear Eyes: a fight no longer blurs or greys your view. Adrenaline's share of First Aid New's screen
 * shader (its blur and its desaturation) reads as nothing; the sway and muffled sound stay for the other unlocks, and
 * pain's own blur and the medicines' colour are wounds, not fear, so they stay. First Aid's pale rim is gone for
 * everyone with its overlays ({@code StatusOverlayMixin}).
 */
@Mixin(targets = "ichttt.mods.firstaid.client.PainVisualEffectsController")
abstract class AdrenalineBlurMixin {
    private static final String SUPPRESSION = "Lichttt/mods/firstaid/client/PainVisualEffectsController;suppressionStrength:F";

    @ModifyExpressionValue(method = {"updateBlurStrength", "getNetColorAmount"}, require = 0,
            at = @At(value = "FIELD", target = SUPPRESSION, opcode = Opcodes.GETFIELD))
    private float exile$clearEyes(float strength) {
        return Bravery.ClientState.has(Bravery.CLEAR_EYES) ? 0 : strength;
    }
}
