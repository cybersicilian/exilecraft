package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.NightPerks;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Filter before the bat's four-block wake search and the owl's LookAtPlayerGoal choose their nearest player. */
@Mixin(TargetingConditions.class)
abstract class NightOwlMixin {
    @Shadow @Final private boolean isCombat;

    @ModifyReturnValue(method = "test", at = @At("RETURN"))
    private boolean exile$quietApproach(boolean matches, LivingEntity source, LivingEntity target) {
        return matches && (isCombat || source == null || !(target instanceof ServerPlayer p) || !NightPerks.unalarmed(source,p));
    }
}
