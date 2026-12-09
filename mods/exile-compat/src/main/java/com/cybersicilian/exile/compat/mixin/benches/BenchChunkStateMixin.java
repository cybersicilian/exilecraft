package com.cybersicilian.exile.compat.mixin.benches;

import com.cybersicilian.exile.compat.benches.CompactBench;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
abstract class BenchChunkStateMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void exile$removeBareCushion(BlockPos pos, BlockState state, boolean moving,
            CallbackInfoReturnable<BlockState> output) {
        BlockState before = output.getReturnValue();
        if (before != null && before.getBlock() == state.getBlock() && state.getBlock() instanceof CompactBench
                && before.getValue(CompactBench.CUSHIONED) && !state.getValue(CompactBench.CUSHIONED)) {
            ((LevelChunk) (Object) this).removeBlockEntity(pos);
        }
    }
}
