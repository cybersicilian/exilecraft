package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.bossfight.BossFights;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A respawn asked for while a boss fight holds it ({@link BossFights#holdsRespawn}) waits: the ask is kept and the
 * player respawns when the hold lifts. Checked on the server thread, after the packet is handed over to it.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class RespawnHoldMixin {
    @Inject(method = "handleClientCommand", cancellable = true, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V"))
    private void exile$respawnHold(ServerboundClientCommandPacket packet, CallbackInfo ci) {
        ServerPlayer player = ((ServerGamePacketListenerImpl) (Object) this).player;
        if (packet.getAction() == ServerboundClientCommandPacket.Action.PERFORM_RESPAWN && !player.wonGame
                && BossFights.holdsRespawn(player)) {
            ci.cancel();
        }
    }
}
