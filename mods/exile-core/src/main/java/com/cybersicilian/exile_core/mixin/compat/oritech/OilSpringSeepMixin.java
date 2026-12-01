package com.cybersicilian.exile_core.mixin.compat.oritech;

import com.cybersicilian.exile_core.world.Seeps;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Oritech's oil spring stands a pillar of still oil, 13 blocks or more, on the ground over each reservoir (its
 * "easy find" fountain). After it places the spring, the pillar is cleared and {@link Seeps} sinks a tar seep flush
 * into the ground at its foot instead: a small black pool on the open shaft, ringed by dead coarse dirt. The shaft
 * and reservoir are Oritech's, unchanged, so a pump on the pool still drains the spring. Only vanilla types are
 * named (no compile dependency on Oritech); applied with Oritech, upstream jar or the fork.
 */
@Pseudo
@Mixin(targets = "rearth.oritech.init.world.features.oil.OilSpringFeature", remap = false)
abstract class OilSpringSeepMixin {
    @Inject(method = "placeStructure", at = @At("TAIL"), require = 0)
    private void exile$seep(BlockPos surfacePos, FeaturePlaceContext<?> context, CallbackInfo ci) {
        WorldGenLevel level = context.level();
        Seeps.place(level, surfacePos, level.getBlockState(surfacePos.below()), context.random());
    }
}
