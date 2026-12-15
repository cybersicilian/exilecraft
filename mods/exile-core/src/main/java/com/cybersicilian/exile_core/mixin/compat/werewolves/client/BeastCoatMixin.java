package com.cybersicilian.exile_core.mixin.compat.werewolves.client;

import com.cybersicilian.exile_core.forms.client.BeastCoat;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Werewolves' beast and survivalist forms in the player's coat colour (#3059, {@link BeastCoat}): the skin Werewolves
 * picked from its own appearance setting gives way to its white skin multiplied by the look's hair or skin colour.
 * Werewolves is read by name only (Exile Core does not compile against it); the third-person body and the
 * first-person paws both ask this method.
 */
@Pseudo
@Mixin(targets = {"de.teamlapen.werewolves.client.render.player.WerewolfPlayerBeastRenderer",
        "de.teamlapen.werewolves.client.render.player.WerewolfPlayerSurvivalistRenderer"}, remap = false)
abstract class BeastCoatMixin {
    @Inject(method = "getTextureLocation(Lnet/minecraft/client/player/AbstractClientPlayer;)Lnet/minecraft/resources/ResourceLocation;",
            at = @At("RETURN"), cancellable = true, remap = false)
    private void exile$coat(AbstractClientPlayer player, CallbackInfoReturnable<ResourceLocation> cir) {
        cir.setReturnValue(BeastCoat.coat(player, cir.getReturnValue()));
    }
}
