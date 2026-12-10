package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile.rules.CampRules;
import com.cybersicilian.exile_core.food.campfire.CampWeather;
import com.cybersicilian.exile_core.workshop.DryingRacks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Weather on the drying rack. The pack's one drying rack is Twilight Forest's (one per wood type; it renders what
 * hangs on it), so Core adds only the weather: sun, wind and smoke from a fire below dry faster, rain on an open rack
 * nearly stops it ({@link CampRules#dryingRate}). The rack's tick calls {@code updateDryingTime(true)} just before it
 * adds its one tick of progress, so this adds or takes away ticks there. Pseudo: skipped when Twilight Forest is
 * absent, and {@code require = 0} so a renamed method in a later Twilight Forest only loses the weather.
 */
@Pseudo
@Mixin(targets = "twilightforest.block.entity.DryingRackBlockEntity")
abstract class DryingRackWeatherMixin extends BlockEntity {
    @Shadow
    protected int dryTime;

    @Unique
    private double exile$rate = 1.0;

    private DryingRackWeatherMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Inject(method = "updateDryingTime", at = @At("TAIL"), require = 0)
    private void exile$weather(boolean drying, CallbackInfo ci) {
        if (!drying || level == null || level.isClientSide()) return;
        if (Math.floorMod(level.getGameTime() + worldPosition.asLong(), 20L) == 0) {
            exile$rate = DryingRacks.rate(level, worldPosition);   // the textile hub's board reads the same rule (#2676)
        }
        dryTime += CampWeather.extraTicks(exile$rate, level.random);
    }
}
