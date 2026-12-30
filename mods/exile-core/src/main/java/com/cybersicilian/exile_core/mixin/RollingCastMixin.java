package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.spellcraft.deck.CastHandling;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.InputEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Let the dodge handler ignore this use. Attacks, unrelated items and prior cancellations stay untouched. */
@Pseudo
@Mixin(targets="net.saksolm.monsterexpansion.event.RollEventsClient", remap=false)
abstract class RollingCastMixin {
    @Inject(method="onInteractionInput",at=@At("HEAD"),cancellable=true)
    private static void exile$storm(InputEvent.InteractionKeyMappingTriggered event, CallbackInfo ci) {
        if (!event.isUseItem()) return;
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        var held = player.getItemInHand(event.getHand());
        if (FightSync.clientHas("channeling.storm_within") && CastHandling.focus(held)
                || FightSync.clientHas("sentinel.shield_up") && com.cybersicilian.exile_core.combat.ParryWindow.guard(held)) ci.cancel();
    }
}
