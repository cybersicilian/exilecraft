package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.soil.SoilAcidRain;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.WeatheringCopperFullBlock;
import net.minecraft.world.level.block.WeatheringCopperGrateBlock;
import net.minecraft.world.level.block.WeatheringCopperSlabBlock;
import net.minecraft.world.level.block.WeatheringCopperStairBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sour rain on copper (#1172, {@link SoilAcidRain#weather}): a weathering copper block, slab, stair or grate under
 * sulphurous rain may take an extra weathering step on its own random tick, so roofs and cladding downwind of a roaster
 * go green sooner in wet weather. Waxed copper does not tick, so wax keeps it off.
 */
@Mixin({WeatheringCopperFullBlock.class, WeatheringCopperSlabBlock.class, WeatheringCopperStairBlock.class,
        WeatheringCopperGrateBlock.class})
abstract class CopperAcidRainMixin {
    @Inject(method = "randomTick", at = @At("HEAD"))
    private void exile$sourRain(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if ((Object) this instanceof WeatheringCopper copper) SoilAcidRain.weather(level, pos, state, copper, random);
    }
}
