package com.cybersicilian.exile_core.mixin.compat.firstaid.client;

import com.cybersicilian.exile_core.skills.Bravery;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Two of Bravery's unlocks: Unflinching (a near miss no longer jolts the view) and Clear Ears (no muffled sound). */
@Mixin(targets = "ichttt.mods.firstaid.client.SuppressionFeedbackController")
abstract class AdrenalineFeedbackMixin {
    @Shadow private float audioMuffleStrength;

    @Inject(method = "onNearMiss", at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$unflinching(Player player, float severity, float lateral, float vertical, CallbackInfo ci) {
        if (Bravery.ClientState.has(Bravery.UNFLINCHING)) ci.cancel();
    }

    @Inject(method = "tick", at = @At("TAIL"), require = 0)
    private void exile$clearEars(Minecraft client, CallbackInfo ci) {
        if (Bravery.ClientState.has(Bravery.CLEAR_EARS)) audioMuffleStrength = 0;
    }
}
