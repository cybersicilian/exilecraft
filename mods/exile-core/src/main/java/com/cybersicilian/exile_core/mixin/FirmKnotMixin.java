package com.cybersicilian.exile_core.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
abstract class FirmKnotMixin {
    // Only excessive tension is suppressed. Death, breaking a fence or deliberately untying still work.
    @Inject(method = "leashTooFarBehaviour", at = @At("HEAD"), cancellable = true)
    private void exile$holdKnot(CallbackInfo callback) {
        var mob = (Mob) (Object) this;
        if (!(mob.getLeashHolder() instanceof LeashFenceKnotEntity knot)) return;
        var data = mob.getPersistentData();
        if (data.contains("exile_firm_knot") && data.getLong("exile_firm_knot") == knot.blockPosition().asLong())
            callback.cancel();
    }
}
