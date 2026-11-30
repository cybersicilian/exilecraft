package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.compat.TreeWork;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The stop-growth tree tonic (#1128): Dynamic Trees' rooty soil skips its tree update (growth, by random tick or bone
 * meal) when a tonic stopped the tree rooted there ({@link TreeWork#stopped}). Pseudo: skipped without Dynamic Trees.
 */
@Pseudo
@Mixin(targets = "com.dtteam.dynamictrees.block.soil.SoilBlock")
abstract class TreeStopGrowthMixin {
    @Inject(method = "updateTree", at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$stopped(BlockState state, Level level, BlockPos pos, RandomSource random, boolean natural, CallbackInfo ci) {
        if (TreeWork.stopped(level, pos)) ci.cancel();
    }
}
