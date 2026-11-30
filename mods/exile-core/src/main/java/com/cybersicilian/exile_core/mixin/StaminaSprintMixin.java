package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.stamina.Stamina;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Gate the transition on both sides, including vanilla's double-tap sprint and fast swimming. */
@Mixin(LivingEntity.class)
abstract class StaminaSprintMixin {
    @ModifyVariable(method = "setSprinting", at = @At("HEAD"), argsOnly = true)
    private boolean exile$staminaSprint(boolean sprinting) {
        return sprinting && (!((Object) this instanceof Player player) || Stamina.canSprint(player));
    }
}
