package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.belt.BeltDriveHolder;
import com.cybersicilian.exile_core.compat.belt.BeltDrives;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The drive pulley (#2383): a belt segment holding one that is broken or dismantled drops it, before Create clears the
 * block entity. Applied only with Create loaded; {@code require = 0}, so a Create without this override only loses the
 * drop (the pulley comes back by sneak-wrenching it off first).
 */
@Mixin(value = BeltBlock.class, remap = false)
abstract class BeltDriveDropMixin {
    @Inject(method = "onRemove", at = @At("HEAD"), require = 0)
    private void exile$dropPulley(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved, CallbackInfo ci) {
        if (!(level instanceof ServerLevel server) || state.is(newState.getBlock())) return;
        if (level.getBlockEntity(pos) instanceof BeltBlockEntity seg && seg instanceof BeltDriveHolder h && h.exile$pulley() != null) {
            BeltDrives.remove(server, seg, null);
        }
    }
}
