package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.storage.BookcaseOcclusion;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Check committed changes, including placements without neighbour notifications. */
@Mixin(ServerLevel.class)
abstract class BookcaseOcclusionMixin {
    @Inject(method = "onBlockStateChange", at = @At("TAIL"))
    private void exile$coverShelf(BlockPos pos, BlockState old, BlockState state, CallbackInfo ci) {
        BookcaseOcclusion.changed((ServerLevel) (Object) this, pos, old, state);
    }

    @Inject(method = "startTickingChunk", at = @At("TAIL"))
    private void exile$checkSavedShelves(LevelChunk chunk, CallbackInfo ci) {
        BookcaseOcclusion.loaded(chunk);
    }
}
