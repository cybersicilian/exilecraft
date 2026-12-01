package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.world.RetiredStations;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A retired brewing stand (a church's, an igloo's, an End ship's) never brews or takes blaze powder, even fed by a
 * funnel: brewing is the alchemy bench and the cauldron's (ledger: mechanic:brewing is cut).
 */
@Mixin(BrewingStandBlockEntity.class)
public abstract class RetiredBrewingStandMixin {
    @Inject(method = "serverTick", at = @At("HEAD"), cancellable = true)
    private static void exile$retired(Level level, BlockPos pos, BlockState state, BrewingStandBlockEntity be, CallbackInfo ci) {
        if (RetiredStations.retired(state)) ci.cancel();
    }
}
