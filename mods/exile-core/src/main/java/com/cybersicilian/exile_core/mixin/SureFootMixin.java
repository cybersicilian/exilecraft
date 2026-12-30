package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.SureFooting;

import com.cybersicilian.exile_core.food.SureFoot;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Caps the ground friction a sure-footed local player moves on, so ice doesn't slide them (#827, {@link SureFoot}). */
@Mixin(LivingEntity.class)
abstract class SureFootMixin {
    @ModifyExpressionValue(method = "travel", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/block/state/BlockState;getFriction(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/Entity;)F"))
    private float exile$sureFoot(float friction) {
        LivingEntity walker = (LivingEntity) (Object) this;
        if (friction > .6F && walker instanceof net.minecraft.world.entity.player.Player p
                && SureFooting.steady(p, p.getBlockStateOn())) friction = .6F;
        return SureFoot.friction(walker, friction);
    }
}
