package com.cybersicilian.exile_core.mixin.compat.weathering;

import com.cybersicilian.exile_core.world.weather.Sky;
import com.ordana.immersive_weathering.data.block_growths.BlockGrowthHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Immersive Weathering's sky tick picks rain, snow or clear sky once per chunk from {@code level.isRaining()}, which
 * the local weather engine keeps false (#650). Ask Exile Core's sky over the chunk's middle instead, so every rain and
 * snow growth (thatch ageing, the weave's rain rust) runs under a storm.
 */
@Mixin(value = BlockGrowthHandler.class, remap = false)
abstract class SkyTickRainMixin {
    @Redirect(method = "performSkyAccessTick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isRaining()Z"))
    private static boolean exile$chunkRain(ServerLevel level, ServerLevel same, LevelChunk chunk, int ticks) {
        return Sky.rainingNear(level, chunk.getPos().getMiddleBlockPosition(level.getSeaLevel()));
    }
}
