package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.world.gen.BaseHeights;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The noise generator's base height is answered from {@link BaseHeights} when this column was scanned before: structure
 * starts ask the same columns many times, and every ask built a noise chunk and scanned the column.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class BaseHeightCacheMixin {
    @Inject(method = "getBaseHeight", at = @At("HEAD"), cancellable = true)
    private void exile$keptHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random,
                                  CallbackInfoReturnable<Integer> cir) {
        if (BaseHeights.ON) {
            int kept = BaseHeights.of(random).get(x, z, BaseHeights.key(type, level));
            if (kept != Integer.MIN_VALUE) {
                cir.setReturnValue(kept);
            }
        }
    }

    @Inject(method = "getBaseHeight", at = @At("RETURN"))
    private void exile$keepHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random,
                                  CallbackInfoReturnable<Integer> cir) {
        if (BaseHeights.ON) {
            BaseHeights.of(random).put(x, z, BaseHeights.key(type, level), cir.getReturnValueI());
        }
    }
}
