package com.cybersicilian.exile_core.mixin.compat.weathering;

import com.cybersicilian.exile_core.world.weather.Sky;
import com.ordana.immersive_weathering.data.block_growths.growths.builtin.IceGrowth;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Ice grows over water by the storm overhead, not vanilla's world-wide weather (#650). */
@Mixin(value = IceGrowth.class, remap = false)
abstract class IceRainMixin {
    @Redirect(method = "tryGrowing", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isRaining()Z"))
    private boolean exile$rain(ServerLevel level, BlockPos pos, BlockState state, ServerLevel same, Supplier<Holder<Biome>> biome) {
        return Sky.rainingNear(level, pos);
    }

    @Redirect(method = "tryGrowing", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isThundering()Z"))
    private boolean exile$thunder(ServerLevel level, BlockPos pos, BlockState state, ServerLevel same, Supplier<Holder<Biome>> biome) {
        return Sky.thunderingNear(level, pos);
    }
}
