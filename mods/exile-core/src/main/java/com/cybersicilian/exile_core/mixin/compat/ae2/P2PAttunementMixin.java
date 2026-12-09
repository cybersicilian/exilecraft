package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.api.features.P2PTunnelAttunement;
import com.cybersicilian.exile_core.compat.ae2.Ae2Tunnels;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * No FE or fluid P2P attunement (#953, {@link Ae2Tunnels}): AE2's trigger-item lookup, by tag or by capability, finds
 * no tunnel the pack refuses. Its one caller is {@code P2PTunnelPart.onUseItemOn}. AE2 19.2; applied only with AE2
 * ({@code CompatMixinPlugin}); {@code require = 0} so an AE2 update loses the rule, not the game.
 */
@Mixin(value = P2PTunnelAttunement.class, remap = false)
abstract class P2PAttunementMixin {
    @Inject(method = "getTunnelPartByTriggerItem", at = @At("RETURN"), cancellable = true, require = 0)
    private static void exile$noCutTunnels(ItemStack trigger, CallbackInfoReturnable<ItemStack> ci) {
        ItemStack tunnel = ci.getReturnValue();
        if (!tunnel.isEmpty() && tunnel != Ae2Tunnels.attuned(tunnel)) ci.setReturnValue(ItemStack.EMPTY);
    }
}
