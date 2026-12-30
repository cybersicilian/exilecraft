package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.FeatAnimals;
import net.minecraft.world.entity.animal.Squid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Squid.class)
abstract class SquidSprayMixin {
    @Inject(method = "spawnInk", at = @At("RETURN"))
    private void exile$inkAvailable(CallbackInfo callback) {
        FeatAnimals.spray((Squid) (Object) this);
    }
}
