package com.cybersicilian.exile_core.mixin.compat.firstaid.client;

import com.cybersicilian.exile_core.skills.Bravery;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * First Aid New's adrenaline display (the pale edge and wash, the swaying view, muffled sound) all reads one figure,
 * set in {@code pack/config/firstaid-server.toml}; Bravery takes its share off it ({@link Bravery.ClientState#left}).
 */
@Mixin(targets = "ichttt.mods.firstaid.FirstAid")
abstract class AdrenalineDisplayMixin {
    @ModifyReturnValue(method = "getSuppressionDisplayMultiplier", require = 0, at = @At("RETURN"))
    private static float exile$nerve(float shown) { return shown * Bravery.ClientState.left(); }
}
