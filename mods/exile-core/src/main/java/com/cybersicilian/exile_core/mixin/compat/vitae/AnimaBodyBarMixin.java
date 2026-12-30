package com.cybersicilian.exile_core.mixin.compat.vitae;

import com.breakinblocks.neovitae.api.soul.AnimaTicket;
import com.breakinblocks.neovitae.api.soul.SyphonResult;
import com.cybersicilian.exile_core.compat.vitae.SigilBodyBar;
import com.breakinblocks.neovitae.common.datacomponent.Anima;
import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_core.body.ExileBody;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A sigil's syphon pays from the body's one bar first ({@link SigilBodyBar}, #383). Neo Vitae 1.1.54: every sigil,
 * one-shot or switched on, pays through {@code Anima.syphonAndDamage}. Applied only with Neo Vitae loaded
 * ({@code CompatMixinPlugin}).
 */
@Mixin(targets = "com.breakinblocks.neovitae.common.datacomponent.Anima", remap = false)
abstract class AnimaBodyBarMixin {
    // Neo Vitae reports success even when hurt() was refused. First Aid owns the actual limb totals.
    @WrapOperation(method = "syphonAndDamage", at = @At(value = "INVOKE",
            target = "Lcom/breakinblocks/neovitae/common/datacomponent/Anima;hurtPlayer("
                    + "Lnet/minecraft/world/entity/player/Player;F)Z"))
    private boolean exile$bloodPaid(Anima network, Player player, float cost, Operation<Boolean> hurt) {
        if (!(player instanceof ServerPlayer p) || p.isCreative()) return hurt.call(network, player, cost);
        BodyHealth before = ExileBody.health(p);
        float vanilla = p.getHealth();
        if (!hurt.call(network, p, cost) || !p.isAlive()) return false;
        if (before == null) return p.getHealth() < vanilla;
        BodyHealth after = ExileBody.health(p);
        if (after == null) return false;
        for (BodyPart part : BodyPart.values()) {
            if (after.health(part) < before.health(part)) return true;
        }
        return false;
    }

    @Inject(method = "syphonAndDamage", at = @At("HEAD"), cancellable = true)
    private void exile$payFromTheBar(Player player, AnimaTicket ticket, CallbackInfoReturnable<SyphonResult> cir) {
        SyphonResult paid = SigilBodyBar.pay(player, ticket);
        if (paid != null) cir.setReturnValue(paid);
    }
}
