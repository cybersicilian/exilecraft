package com.cybersicilian.exile.compat.mixin.snowundertrees;

import com.cybersicilian.exile.compat.SnowBatch;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** The melt walk runs every {@link SnowBatch#EVERY} ticks, so each walk rolls that many times as often. */
@Pseudo
@Mixin(targets = "bl4ckscor3.mod.snowundertrees.SereneSeasonsHandler", remap = false)
public abstract class SnowMeltBatchMixin {
    @ModifyExpressionValue(method = "tryMeltSnowUnderTrees", remap = false,
            at = @At(value = "INVOKE", target = "Lsereneseasons/config/SeasonsConfig$SeasonProperties;meltRolls()I", remap = false))
    private static int exile_compat$batchRolls(int rolls) {
        return rolls * SnowBatch.EVERY;
    }
}
