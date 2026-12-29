package com.cybersicilian.exile_core.mixin.compat.vampirism;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The 1.10.13 level and lord providers enforce at least one point per level via config.
 * Exile's form table already grants actions at the learned skill thresholds (#3056, #3751). */
@Pseudo
@Mixin(targets = "de.teamlapen.vampirism.core.ModSkills", remap = false)
abstract class FormPointsMixin {
    @Inject(method = {"lambda$static$0", "lambda$static$1"}, at = @At("HEAD"), cancellable = true, require = 2)
    private static void exile_core$formOnly(CallbackInfoReturnable<Integer> result) {
        result.setReturnValue(0);
    }
}
