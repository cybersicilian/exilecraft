package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.agility.AgilityRules;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Critters and Companions' grappling hook holds as far as its thrower's Agility lets it (#824,
 * {@link AgilityRules#grappleReach}): half the config's reach at Agility 1, the config's at 50, half again more at 99.
 * The hook reads {@code maxDistance} into its second double local in {@code tick} and lets go past it (server side).
 * Pseudo and {@code require = 0}: skipped without the mod, and a changed method only keeps the mod's own reach.
 */
@Pseudo
@Mixin(targets = "io.github.bonsaistudi0s.crittersandcompanions.common.entity.GrapplingHookEntity")
abstract class GrappleReachMixin {
    @ModifyVariable(method = "tick", at = @At("STORE"), ordinal = 1, require = 0)
    private double exile$reach(double maxDistance) {
        if (((Projectile) (Object) this).getOwner() instanceof ServerPlayer thrower) {
            return AgilityRules.grappleReach(maxDistance, ExileXp.of(thrower).level(Skill.AGILITY));
        }
        return maxDistance;
    }
}
