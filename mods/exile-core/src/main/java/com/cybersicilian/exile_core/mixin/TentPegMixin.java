package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.FeatCamp;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "weather2.weathersystem.storm.TornadoHelper", remap = false)
abstract class TentPegMixin {
    @Inject(method = "canGrab", at = @At("RETURN"), cancellable = true)
    private void exile$peg(Level level, BlockState block, BlockPos pos, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValue() && level instanceof ServerLevel server && (FeatCamp.pegged(server, pos, block)
                || com.cybersicilian.exile_core.skills.LoggingPerks.shelteredByWindbreak(server, pos)))
            result.setReturnValue(false);
    }
}
