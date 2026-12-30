package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.GroveCare;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(value = SaplingBlock.class, targets = "com.dtteam.dynamictrees.block.sapling.DynamicSaplingBlock", remap = false)
abstract class TrainingMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void exile$train(BlockState state, ServerLevel level, BlockPos at, RandomSource source, CallbackInfo ci) {
        if (GroveCare.trained(level, at)) ci.cancel();
    }

    @Inject(method = "performBonemeal", at = @At("HEAD"), cancellable = true)
    private void exile$meal(ServerLevel level, RandomSource source, BlockPos at, BlockState state, CallbackInfo ci) {
        if (GroveCare.trained(level, at)) ci.cancel();
    }
}
