package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.sky.FallFoot;
import com.cybersicilian.exile_wilderness.world.sky.Falls;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A fall in the Welkin ends in the air after its set drop ({@link Falls}): its foot spreads nowhere, neither down nor
 * out to the sides, so the column simply stops rather than fanning into a sheet. Cancelling only the step down would
 * let vanilla spread the foot sideways, as it does for water that lands.
 */
@Mixin(FlowingFluid.class)
public abstract class FallEndMixin {
    @Inject(method = "spread", at = @At("HEAD"), cancellable = true)
    private void exileWilderness$fallEnds(Level level, BlockPos pos, FluidState state, CallbackInfo ci) {
        if (FallFoot.ends(level, pos, state)) {
            ci.cancel();
        }
    }
}
