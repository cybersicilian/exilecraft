package com.cybersicilian.exile_core.mixin.compat.chiselsandbits;

import com.cybersicilian.exile_core.compat.ClassSignatures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Chisels & Bits' block eligibility check (21.1.40) asks {@code ClassUtils.getDeclaringClass} where a block's
 * {@code getDrops} and {@code getShape} (collision) are declared, each time with a new {@code Class<?>[]}. Its metadata
 * cache is keyed by a record holding that array, compared by identity, so every lookup missed and walked the class
 * chain by reflection: the bulk of the first Creative inventory open's 16 s frame (#3076). This hands it the canonical
 * array for the same signature ({@link ClassSignatures}), so equal signatures hit. Classification, eligibility, the
 * cache and its cap are C&B's own and unchanged. The analysis runs in the static lambda behind
 * {@code EligibilityManager.analyse}; named by its pinned synthetic name, {@code require = 0}, so a C&B update that
 * renames it only stops the speed-up ({@code MixinAudit} reports it). Applied only with C&B.
 */
@Pseudo
@Mixin(targets = "mod.chiselsandbits.chiseling.eligibility.EligibilityManager", remap = false)
abstract class EligibilitySignatureMixin {
    @ModifyArg(method = "lambda$analyse$1", remap = false, require = 0, index = 2, at = @At(value = "INVOKE",
            target = "Lmod/chiselsandbits/utils/ClassUtils;getDeclaringClass(Ljava/lang/Class;Ljava/lang/String;[Ljava/lang/Class;)Ljava/lang/Class;",
            remap = false))
    private static Class<?>[] exile$canonicalSignature(Class<?>[] args) { return ClassSignatures.canonical(args); }
}
