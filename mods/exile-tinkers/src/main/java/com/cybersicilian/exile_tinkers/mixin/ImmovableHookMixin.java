package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_tinkers.modifier.Immovable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A full Heavy set can't be reeled in by a fishing hook ({@link Immovable}). */
@Mixin(FishingHook.class)
abstract class ImmovableHookMixin {
    @Inject(method = "pullEntity", at = @At("HEAD"), cancellable = true)
    private void exile_tinkers$immovable(Entity entity, CallbackInfo ci) {
        if (entity instanceof LivingEntity living && Immovable.rooted(living)) {
            ci.cancel();
        }
    }
}
