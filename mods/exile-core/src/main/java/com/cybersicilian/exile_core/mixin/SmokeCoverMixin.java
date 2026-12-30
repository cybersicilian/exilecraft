package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.TrackPerks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class SmokeCoverMixin {
    @Inject(method = "hasLineOfSight", at = @At("HEAD"), cancellable = true)
    private void exile$smoke(Entity target, CallbackInfoReturnable<Boolean> ci) {
        if (TrackPerks.obscured((Entity) (Object) this, target)) ci.setReturnValue(false);
    }
}
