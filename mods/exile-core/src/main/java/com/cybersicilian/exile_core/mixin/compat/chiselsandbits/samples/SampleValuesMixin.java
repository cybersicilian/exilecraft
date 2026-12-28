package com.cybersicilian.exile_core.mixin.compat.chiselsandbits.samples;

import com.cybersicilian.exile_core.client.perf.ChiselSamples;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Collection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Keep both random draws and every eligibility/variant callback in the mod's own code. */
@Pseudo
@Mixin(targets = "mod.chiselsandbits.api.util.BlockInformationUtils", remap = false)
abstract class SampleValuesMixin {
    @WrapOperation(method = "getRandomSupportedInformation(Lnet/minecraft/util/RandomSource;)"
            + "Lmod/chiselsandbits/api/blockinformation/BlockInformation;", require = 0, allow = 4,
            at = @At(value = "INVOKE", target = "Lcom/communi/suggestu/scena/core/registries/"
                    + "IPlatformRegistry;getValues()Ljava/util/Collection;"))
    private static Collection<?> exile$sampleValues(@Coerce Object delegate, Operation<Collection<?>> original) {
        return ChiselSamples.values(delegate, original);
    }
}
