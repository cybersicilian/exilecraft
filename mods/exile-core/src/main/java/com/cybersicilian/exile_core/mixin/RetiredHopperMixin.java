package com.cybersicilian.exile_core.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A placed hopper moves nothing (#959): Create's chutes and funnels are the pack's one item transfer, so the hopper is
 * an ingredient and a decor block only. Its tick neither pushes nor pulls, and items dropped on it stay where they land.
 * The hopper minecart is cut outright (its recipe is removed, docs/progression/ledger/vanilla.csv).
 */
@Mixin(HopperBlockEntity.class)
public abstract class RetiredHopperMixin {
    @Inject(method = "pushItemsTick", at = @At("HEAD"), cancellable = true)
    private static void exile$noTransfer(Level level, BlockPos pos, BlockState state, HopperBlockEntity be, CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(method = "entityInside", at = @At("HEAD"), cancellable = true)
    private static void exile$noPickup(Level level, BlockPos pos, BlockState state, Entity entity, HopperBlockEntity be, CallbackInfo ci) {
        ci.cancel();
    }
}
