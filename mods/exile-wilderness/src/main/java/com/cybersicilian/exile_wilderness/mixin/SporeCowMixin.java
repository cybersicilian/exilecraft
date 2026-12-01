package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.block.HollowBlocks;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mooshrooms are Spore Cows (Ian, 2026-11-30): they live in the Foxfire Hollows, and the red kind carries foxfire on
 * its back. Its mushroom is read through this getter by the back layer's renderer, and by {@link SporeCowShearMixin}
 * when it is sheared, so both show and drop foxfire. The brown kind (a lightning strike) keeps its brown mushrooms.
 */
@Mixin(MushroomCow.MushroomType.class)
abstract class SporeCowMixin {
    @Inject(method = "getBlockState", at = @At("HEAD"), cancellable = true)
    private void exile_wilderness$foxfire(CallbackInfoReturnable<BlockState> cir) {
        if ((Object) this == MushroomCow.MushroomType.RED && HollowBlocks.FOXFIRE.isBound()) {
            cir.setReturnValue(HollowBlocks.FOXFIRE.get().defaultBlockState());
        }
    }
}
