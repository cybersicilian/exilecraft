package com.cybersicilian.exile_core.mixin;

import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Campfires are placed cold; a bow drill (or a later fire starter) lights them (Design tab, By hand: Fire). */
@Mixin(CampfireBlock.class)
abstract class CampfireColdMixin {
    @Inject(method = "getStateForPlacement", at = @At("RETURN"), cancellable = true)
    private void exile$placeCold(BlockPlaceContext ctx, CallbackInfoReturnable<BlockState> ci) {
        BlockState state = ci.getReturnValue();
        if (state != null && state.hasProperty(CampfireBlock.LIT)) ci.setReturnValue(state.setValue(CampfireBlock.LIT, false));
    }
}
