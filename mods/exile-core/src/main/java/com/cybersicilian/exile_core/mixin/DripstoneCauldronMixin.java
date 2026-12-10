package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.alchemy.CauldronDrip;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dripstone finds the pack's cauldron (#1488): vanilla's search under a stalactite tip only takes an
 * {@code AbstractCauldronBlock}, which the pack has none of, so when it finds nothing the search runs again for
 * {@link com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlock} ({@link CauldronDrip#below}). Vanilla then
 * schedules the cauldron's tick, where the drop lands.
 */
@Mixin(PointedDripstoneBlock.class)
abstract class DripstoneCauldronMixin {
    @Inject(method = "findFillableCauldronBelowStalactiteTip", at = @At("RETURN"), cancellable = true)
    private static void exile$packCauldron(Level level, BlockPos tip, Fluid fluid, CallbackInfoReturnable<BlockPos> cir) {
        if (cir.getReturnValue() == null) cir.setReturnValue(CauldronDrip.below(level, tip, fluid));
    }
}
