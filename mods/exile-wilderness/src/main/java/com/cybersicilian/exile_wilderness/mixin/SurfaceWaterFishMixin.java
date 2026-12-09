package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.drainage.SurfaceWater;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla's rule for surface-water animals (salmon, cod, squid, tropical fish, and every mod's fish that uses it) also
 * passes in the drainage plan's water: under running stream water (StreamWaterBlock, not plain Blocks.WATER) and, above
 * sea level, in open water that the sky reaches ({@link SurfaceWater#fishRoom}). Only ever turns a refusal into a yes.
 */
@Mixin(WaterAnimal.class)
public abstract class SurfaceWaterFishMixin {
    @Inject(method = "checkSurfaceWaterAnimalSpawnRules", at = @At("RETURN"), cancellable = true)
    private static void exile$plannedWater(EntityType<? extends WaterAnimal> type, LevelAccessor level, MobSpawnType spawnType,
                                           BlockPos pos, RandomSource random, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && SurfaceWater.fishRoom(level, pos)) {
            cir.setReturnValue(true);
        }
    }
}
