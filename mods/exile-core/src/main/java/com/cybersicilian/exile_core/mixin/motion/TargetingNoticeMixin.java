package com.cybersicilian.exile_core.mixin.motion;

import com.cybersicilian.exile_core.motion.Wariness;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A hostile's combat check on a player that vanilla passes by line of sight passes only once the stealth senses have
 * spotted the player ({@link Wariness}; #2722). Goal targeting and brain sensors both come through here.
 */
@Mixin(TargetingConditions.class)
public abstract class TargetingNoticeMixin {
    @Shadow @Final private boolean isCombat;
    @Shadow private boolean checkLineOfSight;

    @Inject(method = "test", at = @At("RETURN"), cancellable = true)
    private void exile$notice(@Nullable LivingEntity attacker, LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || !isCombat || !checkLineOfSight) return;
        if (!(attacker instanceof Mob mob) || !Wariness.applies(mob, target)) return;
        if (!Wariness.spots(mob, target)) cir.setReturnValue(false);
    }
}
