package com.cybersicilian.exile_core.mixin.character;

import com.cybersicilian.exile_core.character.client.KnownFaces;
import com.cybersicilian.exile_core.character.client.SleeperSkins;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A sleeper with a built look wears it instead of the account skin, on every client (docs/characters.md), and no
 * player shows the account cape or its elytra (Ian, 7 Dec 2026).
 */
@Mixin(AbstractClientPlayer.class)
public abstract class SleeperSkinMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void exile$knownFace(CallbackInfo ci) { KnownFaces.dress((AbstractClientPlayer) (Object) this); }

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void exile$sleeperLook(CallbackInfoReturnable<PlayerSkin> cir) {
        PlayerSkin look = SleeperSkins.skin((AbstractClientPlayer) (Object) this, cir.getReturnValue());
        cir.setReturnValue(look != null ? look : SleeperSkins.capeless(cir.getReturnValue()));
    }
}
