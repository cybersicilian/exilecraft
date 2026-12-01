package net.vansen.fastserverpings.mixin;

import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.vansen.fastserverpings.ServerListPing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces the vanilla server-list ping with {@link ServerListPing}, which returns at once and pings off-thread. */
@Mixin(ServerStatusPinger.class)
public abstract class ServerPingerMixin {
    @Inject(method = "pingServer", at = @At("HEAD"), cancellable = true)
    private void fastserverpings$ping(ServerData entry, Runnable serverListUpdater, Runnable stateUpdater, CallbackInfo ci) {
        ci.cancel();
        ServerListPing.ping(entry, serverListUpdater, stateUpdater);
    }
}
