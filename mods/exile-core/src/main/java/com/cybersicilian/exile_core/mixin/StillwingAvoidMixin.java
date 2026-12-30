package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.alchemy.WildVerbs;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The stillwing draught (#1029): a creature that flees players (a rabbit, a fish, a critter; vanilla's and every mod's
 * that use {@link AvoidEntityGoal}) doesn't flee a drinker, so it can be caught by hand or net.
 */
@Mixin(AvoidEntityGoal.class)
abstract class StillwingAvoidMixin {
    @Shadow protected LivingEntity toAvoid;
    @Shadow @org.spongepowered.asm.mixin.Final protected net.minecraft.world.entity.PathfinderMob mob;

    @Inject(method = "canUse", at = @At("RETURN"), cancellable = true)
    private void exile$stillwing(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && toAvoid instanceof Player p && (WildVerbs.unseen(p)
                || com.cybersicilian.exile_core.skills.CompanionPerks.trusts(mob,p))) cir.setReturnValue(false);
    }
}
