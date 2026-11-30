package com.cybersicilian.exile_core.mixin.weather;

import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.WeatherCheck;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The {@code weather_check} loot condition (Channeling's "only in a thunderstorm", weather loot) asked of the storm
 * over the context's origin when the weather is local (#481). Without an origin, vanilla answers.
 */
@Mixin(WeatherCheck.class)
abstract class WeatherCheckMixin {
    @Shadow @Final private Optional<Boolean> isRaining;
    @Shadow @Final private Optional<Boolean> isThundering;

    @Inject(method = "test(Lnet/minecraft/world/level/storage/loot/LootContext;)Z", at = @At("HEAD"), cancellable = true)
    private void exile$skyWeather(LootContext context, CallbackInfoReturnable<Boolean> cir) {
        Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
        if (origin == null) return;
        Boolean sky = Sky.weatherCheck(isRaining, isThundering, context.getLevel(), BlockPos.containing(origin));
        if (sky != null) cir.setReturnValue(sky);
    }
}
