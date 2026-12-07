package com.cybersicilian.exile_core.mixin.compat.astikor;

import com.cybersicilian.exile_core.compat.astikor.CargoHolds;
import com.jusipat.astikorcartsredux.entity.AbstractCargoCart;
import com.jusipat.astikorcartsredux.entity.AbstractDrawnInventoryEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The inventory key on a goods cart you ride opens its weighed hold, not Astikor's chest. */
@Mixin(value = AbstractDrawnInventoryEntity.class, remap = false)
abstract class HoldOpenMixin {
    @Inject(method = "openCustomInventoryScreen", at = @At("HEAD"), cancellable = true)
    private void exile$openHold(Player player, CallbackInfo ci) {
        if ((Object) this instanceof AbstractCargoCart cart && CargoHolds.kind(cart).isPresent()) {
            if (player instanceof ServerPlayer server) CargoHolds.open(server, cart);
            ci.cancel();
        }
    }
}
