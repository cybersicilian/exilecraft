package com.cybersicilian.exile_core.mixin.character;

import com.cybersicilian.exile_core.character.client.KnownFaces;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A player on the list (the tab list, chat heads) shows its character's look (docs/characters.md § Wherever you are shown). */
@Mixin(PlayerInfo.class)
public abstract class PlayerInfoSkinMixin {
    @Shadow @Final private GameProfile profile;

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void exile$characterSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        cir.setReturnValue(KnownFaces.skin(profile.getId(), cir.getReturnValue()));
    }
}
