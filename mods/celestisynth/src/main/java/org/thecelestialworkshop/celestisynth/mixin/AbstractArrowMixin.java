package org.thecelestialworkshop.celestisynth.mixin;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.thecelestialworkshop.celestisynth.common.entity.projectile.RainfallArrow;

/**
 * Rainfall Serenity's laser arrows hit for their base damage whatever their speed, and keep flying
 * instead of bouncing off a target that took no damage.
 */
@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin {

    @Unique
    private boolean celestisynth$isRainfall() {
        return (Object) this instanceof RainfallArrow;
    }

    @WrapOperation(method = "onHitEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;length()D"))
    private double celestisynth$fixedSpeed(Vec3 instance, Operation<Double> original) {
        return celestisynth$isRainfall() ? 1 : original.call(instance);
    }

    // 1.21 bounces through deflect(REVERSE) before damping the speed; upstream (1.20.1) only had the damping.
    @WrapOperation(method = "onHitEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/AbstractArrow;deflect(Lnet/minecraft/world/entity/projectile/ProjectileDeflection;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Z)Z"))
    private boolean celestisynth$noDeflect(AbstractArrow instance, ProjectileDeflection deflection, Entity entity, Entity owner, boolean byPlayer, Operation<Boolean> original) {
        return !celestisynth$isRainfall() && original.call(instance, deflection, entity, owner, byPlayer);
    }

    @WrapWithCondition(method = "onHitEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/AbstractArrow;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private boolean celestisynth$keepMovement(AbstractArrow instance, Vec3 motion) {
        return !celestisynth$isRainfall();
    }
}
