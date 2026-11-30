package com.cybersicilian.exile_core.mixin.weather;

import com.cybersicilian.exile_core.world.weather.Sky;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla's precipitation tick asks the positionless {@code isRaining()}, which a local weather engine leaves false,
 * so cauldrons (and any block that catches rain or snow) would never fill. After it, the block on top of the column
 * catches whatever the storm overhead drops ({@link Sky#catchPrecipitation}, #510). Snow cover stays the engine's.
 */
@Mixin(ServerLevel.class)
abstract class PrecipitationBlockMixin {
    @Inject(method = "tickPrecipitation", at = @At("TAIL"))
    private void exile$skyPrecipitation(BlockPos column, CallbackInfo ci) {
        Sky.catchPrecipitation((ServerLevel) (Object) this, column);
    }
}
