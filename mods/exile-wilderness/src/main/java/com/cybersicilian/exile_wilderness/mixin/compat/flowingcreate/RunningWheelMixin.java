package com.cybersicilian.exile_wilderness.mixin.compat.flowingcreate;

import com.cybersicilian.exile_wilderness.block.RunningFluid;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * With Flowing Fluids, a Create water wheel reads only the flow Flowing Fluids saw move lately or its own river
 * current, never the fluid's own flow, so a wheel set in a stream (which holds still, {@link RunningFluid}) would not
 * turn. Where the water at a wheel's rim is running, the wheel reads its heading, as Create does without Flowing
 * Fluids. Priority 900 runs this before Flowing Fluids' own head-of-method hook (1000), which then never sees it.
 */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.waterwheel.WaterWheelBlockEntity", remap = false, priority = 900)
abstract class RunningWheelMixin extends BlockEntity {
    private RunningWheelMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "getFlowVectorAtPosition", at = @At("HEAD"), cancellable = true)
    private void exileWilderness$runningWheel(BlockPos pos, CallbackInfoReturnable<Vec3> cir) {
        if (level != null && RunningFluid.is(level.getBlockState(pos))) {
            cir.setReturnValue(level.getFluidState(pos).getFlow(level, pos));
        }
    }
}
