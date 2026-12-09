package com.cybersicilian.exile_core.mixin.power;

import com.cybersicilian.exile_core.power.PowerCells;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Switches pass on only the power they are given ({@link PowerCells#unpowered}): a block in
 * {@code #exile_core:needs_power} emits nothing, weak or strong, unless a power source touches it.
 *
 * <p>Read on the way out, and only when the block gives a signal: every block's signal is asked on every neighbour and
 * redstone check, almost always 0, and a cancellable head inject allocated its callback and ran the tag check on each
 * (FPS pass, 4 Dec).
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class SignalNeedsPowerMixin {
    @ModifyReturnValue(method = "getSignal", at = @At("RETURN"))
    private int exile$weakNeedsPower(int signal, BlockGetter level, BlockPos pos, Direction direction) {
        return signal > 0 && PowerCells.unpowered((BlockState) (Object) this, level, pos) ? 0 : signal;
    }

    @ModifyReturnValue(method = "getDirectSignal", at = @At("RETURN"))
    private int exile$strongNeedsPower(int signal, BlockGetter level, BlockPos pos, Direction direction) {
        return signal > 0 && PowerCells.unpowered((BlockState) (Object) this, level, pos) ? 0 : signal;
    }
}
