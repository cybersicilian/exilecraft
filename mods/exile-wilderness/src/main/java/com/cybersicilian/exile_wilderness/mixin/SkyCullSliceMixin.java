package com.cybersicilian.exile_wilderness.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fills a noise slice as far as the slice goes: the sky cull cuts them short (SkyCullChunkMixin). */
@Mixin(targets = "net.minecraft.world.level.levelgen.NoiseChunk$1")
public abstract class SkyCullSliceMixin {
    @ModifyExpressionValue(method = "fillAllDirectly", at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/level/levelgen/NoiseChunk;cellCountY:I"))
    private int exile$asFarAsTheSlice(int cells, @Local(argsOnly = true) double[] slice) {
        return Math.min(cells, slice.length - 1);
    }
}
