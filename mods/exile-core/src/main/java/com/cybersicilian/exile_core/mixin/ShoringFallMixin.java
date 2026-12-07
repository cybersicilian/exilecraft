package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.Shoring;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mining's Shoring (#2421): a loose block (sand, gravel, anything that falls) held up by a prop ({@link Shoring#holds})
 * doesn't drop on its scheduled tick. Nothing reschedules it, so a held block costs nothing until it is disturbed again.
 */
@Mixin(FallingBlock.class)
abstract class ShoringFallMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void exile$shored(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (FallingBlock.isFree(level.getBlockState(pos.below())) && Shoring.holds(level, pos)) ci.cancel();
    }
}
