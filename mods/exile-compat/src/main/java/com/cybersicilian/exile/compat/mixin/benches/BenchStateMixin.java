package com.cybersicilian.exile.compat.mixin.benches;

import com.cybersicilian.exile.compat.benches.CompactBench;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BenchStateMixin {
    @ModifyReturnValue(method = "hasBlockEntity", at = @At("RETURN"))
    private boolean exile$onlyCushioned(boolean hasEntity) {
        if (!hasEntity) return false;
        BlockState state = (BlockState) (Object) this;
        return !(state.getBlock() instanceof CompactBench) || state.getValue(CompactBench.CUSHIONED);
    }
}
