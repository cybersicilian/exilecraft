package com.cybersicilian.exile_core.mixin.weather;

import com.cybersicilian.exile_core.world.weather.Sky;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * With a local weather engine (WS&amp;T keeps vanilla's world-wide rain off), "is it raining on this block" is the
 * sky's answer, so everything that asks vanilla per block (farmland, fire, an entity in the rain, a fishing bobber,
 * other mods) sees the storm overhead (#481). Server side only; the client's rain is the engine's to draw.
 */
@Mixin(Level.class)
abstract class LevelRainMixin {
    @Inject(method = "isRainingAt", at = @At("HEAD"), cancellable = true)
    private void exile$skyRain(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        Boolean sky = Sky.vanillaRainingAt((Level) (Object) this, pos);
        if (sky != null) cir.setReturnValue(sky);
    }
}
