package com.cybersicilian.exile.compat.mixin.gravestone;

import com.cybersicilian.exile.compat.gravestone.DeathLikeness;
import com.cybersicilian.exile_core.skills.Undertaking;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.maxhenkel.gravestone.corelib.death.Death;
import de.maxhenkel.gravestone.corelib.death.DeathEvents;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** LivingEntity does not update lastDamageSource until after the death event. */
@Mixin(value=DeathEvents.class,remap=false)
abstract class LastBlowMixin {
    @ModifyExpressionValue(method="playerDeath(Lnet/neoforged/neoforge/event/entity/living/LivingDeathEvent;)V",
            at=@At(value="INVOKE",target="Lde/maxhenkel/gravestone/corelib/death/Death;fromPlayer(Lnet/minecraft/world/entity/player/Player;)Lde/maxhenkel/gravestone/corelib/death/Death;"),remap=false)
    private Death exile_compat$record(Death death,LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player)
            Undertaking.remember(player,death.getId(),death.getAllItems(),DeathLikeness.of(death),event.getSource());
        return death;
    }
}
