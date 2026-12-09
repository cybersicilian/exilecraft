package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.block.StreamLavaBlock;
import com.cybersicilian.exile_wilderness.block.StreamWaterBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Running water's (and running lava's) flow is the heading its block stores, not one worked out from its neighbours' heights (a spill's
 * sheets too; a falling curtain keeps vanilla's): so the
 * renderer (vanilla's and Sodium's both ask FluidState.getFlow) draws the flowing texture turned downstream, and
 * vanilla's fluid push carries what floats in it the same way, on the server and on the client that steers a boat.
 */
@Mixin(FlowingFluid.class)
public abstract class StreamFlowMixin {
    @Inject(method = "getFlow", at = @At("HEAD"), cancellable = true)
    private void exileWilderness$streamFlow(BlockGetter level, BlockPos pos, FluidState fluid, CallbackInfoReturnable<Vec3> cir) {
        if (fluid.isSource() || !fluid.getValue(FlowingFluid.FALLING)) { // a fall keeps vanilla's downward pull
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof StreamWaterBlock || state.getBlock() instanceof StreamLavaBlock) {
                cir.setReturnValue(StreamWaterBlock.flow(state));
            }
        }
    }
}
