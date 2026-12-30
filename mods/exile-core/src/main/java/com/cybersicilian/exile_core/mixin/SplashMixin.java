package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.RestPerks;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** A soaking counts as wet for combat and fire, without making a creature swim on dry ground. */
@Mixin(Entity.class)
abstract class SplashMixin implements RestPerks.Soaked {
    @Unique private long exile$wetUntil;
    @Override public void exile$soak(long until) { exile$wetUntil = until; }

    @ModifyReturnValue(method = {"isInWaterOrRain","isInWaterRainOrBubble"}, at = @At("RETURN"))
    private boolean exile$wet(boolean result) {
        return result || exile$wetUntil>0 && ((Entity)(Object)this).level().getGameTime()<exile$wetUntil;
    }
}
