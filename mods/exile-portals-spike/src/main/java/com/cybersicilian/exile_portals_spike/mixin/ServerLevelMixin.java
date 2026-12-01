package com.cybersicilian.exile_portals_spike.mixin;

import com.cybersicilian.exile_portals_spike.server.SpikeServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every client-visible block change funnels through sendBlockUpdated: far-box deltas are read here. */
@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    @Inject(method = "sendBlockUpdated", at = @At("HEAD"))
    private void exilePortalsSpike$delta(BlockPos pos, BlockState oldState, BlockState newState, int flags, CallbackInfo ci) {
        SpikeServer.blockChanged((ServerLevel) (Object) this, pos, newState);
    }
}
