package com.cybersicilian.exile_portals.mixin;

import com.cybersicilian.exile_portals.client.ClientCrossing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Sounds carry across a crossing (#2993; the spike's finding 6). {@code Minecraft.setLevel} stops every sound on its
 * way to the new level ({@code updateScreenAndTick}); for the one level change a window crossing makes, the music, the
 * ambience and the player's own sounds play on ({@link ClientCrossing#leaveBehind}). Not required: if the call has
 * moved in a later Minecraft, sounds stop on a crossing as they did before.
 */
@Mixin(Minecraft.class)
abstract class MinecraftSoundCarryMixin {
    @Redirect(method = "updateScreenAndTick", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundManager;stop()V"))
    private void exilePortals$carrySounds(SoundManager sounds) {
        if (ClientCrossing.carrying()) ClientCrossing.leaveBehind(sounds);
        else sounds.stop();
    }
}
