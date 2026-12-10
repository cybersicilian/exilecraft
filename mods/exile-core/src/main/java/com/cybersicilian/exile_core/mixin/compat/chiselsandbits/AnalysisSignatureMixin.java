package com.cybersicilian.exile_core.mixin.compat.chiselsandbits;

import com.cybersicilian.exile_core.compat.ClassSignatures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * The same canonical signatures as {@link EligibilitySignatureMixin} for the three {@code ClassUtils} lookups in
 * {@code BlockEligibilityAnalysisData.createFromState} ({@code getDestroyProgress} and both
 * {@code getExplosionResistance}), which the eligibility check reaches on the same path and which miss the same way
 * (#3076). Applied only with Chisels & Bits; {@code require = 0}.
 */
@Pseudo
@Mixin(targets = "mod.chiselsandbits.chiseling.eligibility.BlockEligibilityAnalysisData", remap = false)
abstract class AnalysisSignatureMixin {
    @ModifyArg(method = "createFromState", remap = false, require = 0, index = 2, at = @At(value = "INVOKE",
            target = "Lmod/chiselsandbits/utils/ClassUtils;getDeclaringClass(Ljava/lang/Class;Ljava/lang/String;[Ljava/lang/Class;)Ljava/lang/Class;",
            remap = false))
    private static Class<?>[] exile$canonicalSignature(Class<?>[] args) { return ClassSignatures.canonical(args); }
}
