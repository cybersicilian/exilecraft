package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.compat.SpeciesFeature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.HugeFungusFeature;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Catch direct placements after biome selection, without scanning generated chunks or player builds. */
@Mixin({TreeFeature.class, HugeFungusFeature.class})
abstract class LivingTreeMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void exileCore$livingTree(FeaturePlaceContext<?> context, CallbackInfoReturnable<Boolean> result) {
        SpeciesFeature.replaceTree(context).ifPresent(result::setReturnValue);
    }
}
