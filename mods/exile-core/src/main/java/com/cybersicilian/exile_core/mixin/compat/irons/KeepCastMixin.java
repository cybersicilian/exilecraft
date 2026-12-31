package com.cybersicilian.exile_core.mixin.compat.irons;

import com.cybersicilian.exile_core.skills.SpellContact;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.redspace.ironsspellbooks.player.ServerPlayerEvents;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Guard only the interruption inside damage handling, never cancellation by the player. */
@Mixin(value = ServerPlayerEvents.class,remap = false)
abstract class KeepCastMixin {
    @WrapWithCondition(method="onLivingIncomingDamage",require=1,at=@At(value="INVOKE",
            target="Lio/redspace/ironsspellbooks/api/util/Utils;serverSideCancelCast(Lnet/minecraft/server/level/ServerPlayer;)V"))
    private static boolean exile$keep(ServerPlayer p,LivingIncomingDamageEvent e) {
        return !SpellContact.holds(p,e.getSource());
    }
}
