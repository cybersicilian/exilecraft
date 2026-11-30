package com.cybersicilian.exile_core.mixin.compat.enderio.client;

import com.cybersicilian.exile_core.compat.enderio.WornReveal;
import com.enderio.enderio.client.content.conduits.model.facades.FacadeUtil;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ender IO hides facades (shows the wires behind them) only for an item in hand tagged
 * {@code #enderio:enderio/hide_facades}; wearing a wiring lens ({@link WornReveal}) does the same (#408).
 */
@Mixin(value = FacadeUtil.class, remap = false)
abstract class FacadeRevealMixin {
    @Inject(method = "areFacadesVisible(Lnet/minecraft/world/entity/player/Player;)Z", at = @At("HEAD"), cancellable = true)
    private static void exile$wornLensReveals(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (player != null && WornReveal.wearing(player)) cir.setReturnValue(false);
    }
}
