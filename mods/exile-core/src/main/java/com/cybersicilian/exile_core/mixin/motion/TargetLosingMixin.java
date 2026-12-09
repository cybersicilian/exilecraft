package com.cybersicilian.exile_core.mixin.motion;

import com.cybersicilian.exile_core.motion.Wariness;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A hostile hunting a player gives them up once it has not noticed them for {@code Alert.LOSE_TICKS}, by the stealth
 * senses rather than vanilla's line of sight ({@link Wariness}; #2722).
 */
@Mixin(TargetGoal.class)
public abstract class TargetLosingMixin {
    @Shadow @Final protected Mob mob;
    @Shadow protected LivingEntity targetMob;

    @Inject(method = "canContinueToUse", at = @At("RETURN"), cancellable = true)
    private void exile$lose(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) return;
        LivingEntity target = mob.getTarget() != null ? mob.getTarget() : targetMob;
        if (target == null || !Wariness.applies(mob, target) || Wariness.keeps(mob, target)) return;
        mob.setTarget(null);
        targetMob = null;
        cir.setReturnValue(false);
    }
}
