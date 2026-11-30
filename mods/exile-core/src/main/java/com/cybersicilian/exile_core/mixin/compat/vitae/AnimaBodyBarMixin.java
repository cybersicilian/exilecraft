package com.cybersicilian.exile_core.mixin.compat.vitae;

import com.breakinblocks.neovitae.api.soul.AnimaTicket;
import com.breakinblocks.neovitae.api.soul.SyphonResult;
import com.cybersicilian.exile_core.compat.vitae.SigilBodyBar;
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
    @Inject(method = "syphonAndDamage", at = @At("HEAD"), cancellable = true)
    private void exile$payFromTheBar(Player player, AnimaTicket ticket, CallbackInfoReturnable<SyphonResult> cir) {
        SyphonResult paid = SigilBodyBar.pay(player, ticket);
        if (paid != null) cir.setReturnValue(paid);
    }
}
