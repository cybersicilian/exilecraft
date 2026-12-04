package com.cybersicilian.exile_core.mixin.power;

import com.cybersicilian.exile_core.power.PowerCells;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Switches pass on only the power they are given ({@link PowerCells#unpowered}): a block in
 * {@code #exile_core:needs_power} emits nothing, weak or strong, unless a power source touches it.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class SignalNeedsPowerMixin {
    @Inject(method = "getSignal", at = @At("HEAD"), cancellable = true)
    private void exile$weakNeedsPower(BlockGetter level, BlockPos pos, Direction direction, CallbackInfoReturnable<Integer> cir) {
        if (PowerCells.unpowered((BlockState) (Object) this, level, pos)) cir.setReturnValue(0);
    }

    @Inject(method = "getDirectSignal", at = @At("HEAD"), cancellable = true)
    private void exile$strongNeedsPower(BlockGetter level, BlockPos pos, Direction direction, CallbackInfoReturnable<Integer> cir) {
        if (PowerCells.unpowered((BlockState) (Object) this, level, pos)) cir.setReturnValue(0);
    }
}
