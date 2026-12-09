package com.cybersicilian.exile_core.mixin.weather;

import com.cybersicilian.exile_core.alchemy.SplashMarks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The potash wash (#2190): a block inside a fireproofed patch ({@link SplashMarks.Kind#FIREPROOF}) neither catches
 * from a neighbouring fire nor burns away, and fire doesn't spread into the air there.
 */
@Mixin(FireBlock.class)
abstract class FireproofWashMixin {
    @Inject(method = "checkBurnOut", at = @At("HEAD"), cancellable = true)
    private void exile$washedDoesNotBurn(Level level, BlockPos pos, int chance, RandomSource random, int age, Direction face,
                                         CallbackInfo ci) {
        if (SplashMarks.in(level, SplashMarks.Kind.FIREPROOF, pos)) ci.cancel();
    }

    @Inject(method = "getIgniteOdds(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)I", at = @At("HEAD"),
            cancellable = true)
    private void exile$washedDoesNotCatch(LevelReader level, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (SplashMarks.in(level, SplashMarks.Kind.FIREPROOF, pos)) cir.setReturnValue(0);
    }
}
