package com.cybersicilian.exile_core.mixin.compat.weathering;

import com.cybersicilian.exile_core.compat.weathering.LeafPileTwins;
import com.ordana.immersive_weathering.util.WeatheringHelper;
import java.util.Optional;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Leaves with no pile of their own shed their twin's ({@link LeafPileTwins}): Dynamic Trees' leaves, #651. */
@Mixin(value = WeatheringHelper.class, remap = false)
abstract class LeafPileTwinMixin {
    @Inject(method = "getFallenLeafPile", at = @At("RETURN"), cancellable = true)
    private static void exile$twinPile(BlockState leaves, CallbackInfoReturnable<Optional<Block>> cir) {
        if (cir.getReturnValue().isEmpty()) {
            LeafPileTwins.twin(leaves.getBlock()).ifPresent(t -> cir.setReturnValue(WeatheringHelper.getFallenLeafPile(t.defaultBlockState())));
        }
    }
}
