package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.infinity.InfinityField;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Accelerate natural local processes without re-entering the world tick or advancing the server clock. */
@Mixin(ServerLevel.class)
abstract class EngineTimeMixin {
    @WrapOperation(method = "tickChunk", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/block/state/BlockState;randomTick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"))
    private void exile$secondTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random,
                                  Operation<Void> original) {
        original.call(state, level, pos, random);
        if (!InfinityField.contains(level, pos, "time")) return;
        var next = level.getBlockState(pos);
        if (next.getBlock() == state.getBlock() && next.isRandomlyTicking())
            original.call(next, level, pos, random);
    }
}
