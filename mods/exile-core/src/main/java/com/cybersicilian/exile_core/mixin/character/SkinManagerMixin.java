package com.cybersicilian.exile_core.mixin.character;

import com.cybersicilian.exile_core.character.client.KnownFaces;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.resources.SkinManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A skin asked for by account (player heads, grave skulls, map markers) is its character's look, for a player met online. */
@Mixin(SkinManager.class)
public abstract class SkinManagerMixin {
    @Inject(method = "getInsecureSkin", at = @At("RETURN"), cancellable = true)
    private void exile$characterSkin(GameProfile profile, CallbackInfoReturnable<PlayerSkin> cir) {
        cir.setReturnValue(KnownFaces.skin(profile.getId(), cir.getReturnValue()));
    }
}
