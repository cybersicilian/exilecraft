package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.boost.MachineBoosts;
import com.cybersicilian.exile_core.compat.MachineRuns;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntityTicker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Echo cores in Create machines (#1116): while an echo-cored block entity ticks (its own tick or a rushed extra one,
 * both through this ticker), {@link MachineBoosts#echoTicking()} is true, so the recipe it rolls doubles
 * ({@link ProcessingOutputMixin}). Server and client alike; only the server rolls recipes. The ticking machine is also
 * what a rolled recipe's first run is credited to ({@link MachineRuns}, #81).
 */
@Mixin(value = SmartBlockEntityTicker.class, remap = false)
abstract class SmartTickerMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void exile$echoStart(Level level, BlockPos pos, BlockState state, BlockEntity be, CallbackInfo ci) {
        if (level.isClientSide) return;
        MachineBoosts.ticking(be);
        MachineRuns.ticking(be);
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void exile$echoEnd(Level level, BlockPos pos, BlockState state, BlockEntity be, CallbackInfo ci) {
        if (level.isClientSide) return;
        MachineBoosts.ticking(null);
        MachineRuns.ticking(null);
    }
}
