package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.client.motion.Swings;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every block change the client renders passes here with its old and new state, so a door, trapdoor or fence gate
 * that opens or shuts starts a swing ({@link Swings}) before its section is marked for rebuild. When a swing starts,
 * the section is rebuilt on this thread at once (as for the player's own clicks), so the still block is gone from the
 * mesh in the same frame the swinging one is first drawn. Sodium overwrites {@code setBlockDirty}, not this method.
 */
@Mixin(LevelRenderer.class)
abstract class SwingStartMixin {
    @Shadow
    private void setBlockDirty(BlockPos pos, boolean reRenderOnMainThread) {}

    @Inject(method = "blockChanged", at = @At("HEAD"), cancellable = true)
    private void exile$startSwing(BlockGetter level, BlockPos pos, BlockState oldState, BlockState newState, int flags,
            CallbackInfo ci) {
        if (Swings.onBlockChanged(pos, oldState, newState) && (flags & 8) == 0) {
            setBlockDirty(pos, true);
            ci.cancel();
        }
    }
}
