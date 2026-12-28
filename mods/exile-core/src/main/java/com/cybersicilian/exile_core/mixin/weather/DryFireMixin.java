package com.cybersicilian.exile_core.mixin.weather;

import com.cybersicilian.exile_core.house.DryWeathering;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Modify only vanilla fire's two fuel queries. Keep the actual neighbour, face and other mods' original ratings. */
@Mixin(FireBlock.class)
abstract class DryFireMixin {
    @WrapOperation(method = "checkBurnOut", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getFlammability(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)I"))
    private int exile$burn(BlockState state, BlockGetter level, BlockPos pos, Direction face, Operation<Integer> original) {
        return DryWeathering.odds(level, pos, state, original.call(state, level, pos, face));
    }

    @WrapOperation(method = "getIgniteOdds(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)I",
            at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getFireSpreadSpeed(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)I"))
    private int exile$spread(BlockState state, BlockGetter level, BlockPos pos, Direction face, Operation<Integer> original) {
        return DryWeathering.odds(level, pos, state, original.call(state, level, pos, face));
    }
}
