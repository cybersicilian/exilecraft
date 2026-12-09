package com.cybersicilian.exile_core.mixin.compat.firstaid.client;

import com.cybersicilian.exile_core.skills.Bravery;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * First Aid New's camera feedback. The screen wobble (the view rolling side to side under shake and adrenaline) is
 * gone for everyone (Ian, 9 Dec 2026: "ditch the first aid screen wobble"). Two of Bravery's unlocks act here too:
 * Unflinching (a near miss no longer jolts the view) and Clear Ears (no muffled sound).
 */
@Mixin(targets = "ichttt.mods.firstaid.client.SuppressionFeedbackController")
abstract class AdrenalineFeedbackMixin {
    @Shadow private float audioMuffleStrength;

    /** The roll is the whole wobble; the near-miss jolt (yaw and pitch) and the narrowed view stay. */
    @WrapWithCondition(method = "applyCameraAngles", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/client/event/ViewportEvent$ComputeCameraAngles;setRoll(F)V"))
    private boolean exile$noWobble(ViewportEvent.ComputeCameraAngles event, float roll) {
        return false;
    }

    @Inject(method = "onNearMiss", at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$unflinching(Player player, float severity, float lateral, float vertical, CallbackInfo ci) {
        if (Bravery.ClientState.has(Bravery.UNFLINCHING)) ci.cancel();
    }

    @Inject(method = "tick", at = @At("TAIL"), require = 0)
    private void exile$clearEars(Minecraft client, CallbackInfo ci) {
        if (Bravery.ClientState.has(Bravery.CLEAR_EARS)) audioMuffleStrength = 0;
    }
}
