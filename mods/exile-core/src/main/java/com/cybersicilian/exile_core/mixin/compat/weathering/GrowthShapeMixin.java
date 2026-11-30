package com.cybersicilian.exile_core.mixin.compat.weathering;

import com.ordana.immersive_weathering.data.block_growths.growths.ConfigurableBlockGrowth;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A block that weathers in place keeps its shape (#648): Immersive Weathering places the grown block's default state,
 * so a {@code target_self} growth now copies every property the two blocks share (a slab's half, a stair's facing
 * and shape, a wall's sides, waterlogging). That lets the pack's weave pair shaped blocks too
 * ({@code tools/progression/generators/weathering/gen_weave.py}).
 */
@Mixin(value = ConfigurableBlockGrowth.class, remap = false)
abstract class GrowthShapeMixin {
    @Shadow @Final private boolean targetSelf;

    @Inject(method = "getStateToPlace", at = @At("RETURN"), cancellable = true)
    private void exile$keepShape(BlockState toPlace, BlockState existing, Level level, BlockPos pos,
                                 CallbackInfoReturnable<BlockState> cir) {
        if (targetSelf && existing.getBlock() != toPlace.getBlock()) {
            cir.setReturnValue(cir.getReturnValue().getBlock().withPropertiesOf(existing));
        }
    }
}
