package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.client.SprintDirection;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Aim only the local sprint jump's existing impulse along travel, without rotating the view. */
@Mixin(LivingEntity.class)
abstract class SprintJumpMixin {
    @ModifyExpressionValue(method = "jumpFromGround()V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getYRot()F"))
    private float exile$jumpHeading(float yaw) {
        if (!((Object) this instanceof LocalPlayer player) || !SprintDirection.onFoot(player)) return yaw;
        return SprintDirection.jumpYaw(yaw, player.input.forwardImpulse, player.input.leftImpulse);
    }
}
