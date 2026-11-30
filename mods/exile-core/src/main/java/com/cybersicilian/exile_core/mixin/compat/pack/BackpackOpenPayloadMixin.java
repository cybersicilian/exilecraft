package com.cybersicilian.exile_core.mixin.compat.pack;

import com.cybersicilian.exile_core.compat.pack.PackHosting;
import net.minecraft.world.entity.player.Player;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;
import net.p3pp3rf1y.sophisticatedbackpacks.network.BackpackOpenPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sophisticated's open paths for the worn pack (its open key; back from its settings; back up from a backpack inside
 * it) open the inventory the worn pack hosts instead of the plain backpack screen ({@link PackHosting}).
 */
@Mixin(value = BackpackOpenPayload.class, remap = false)
abstract class BackpackOpenPayloadMixin {
    @Inject(method = "openBackpack(Lnet/minecraft/world/entity/player/Player;Lnet/p3pp3rf1y/sophisticatedbackpacks/common/gui/BackpackContext;)V",
            at = @At("HEAD"), cancellable = true)
    private static void exile$openAsInventory(Player player, BackpackContext context, CallbackInfo ci) {
        if (context instanceof BackpackContextItemAccess item
                && PackHosting.opensWorn(player, context, item.exile$handlerName(), item.exile$identifier())
                && PackHosting.openWorn(player)) ci.cancel();
    }

    @Inject(method = "findAndOpenFirstBackpack(Lnet/minecraft/world/entity/player/Player;)V", at = @At("HEAD"), cancellable = true)
    private static void exile$openWorn(Player player, CallbackInfo ci) {
        if (PackHosting.openWorn(player)) ci.cancel();
    }
}
