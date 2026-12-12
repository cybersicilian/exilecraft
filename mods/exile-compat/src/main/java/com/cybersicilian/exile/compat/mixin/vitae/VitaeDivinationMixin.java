package com.cybersicilian.exile.compat.mixin.vitae;

import com.cybersicilian.exile_core.character.Characters;
import com.mojang.authlib.GameProfile;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The Divination Sigil says whose network an item is bound to by comparing its binding with the holder's profile id;
 * bindings name the character now (#2841), so it reads the character's id ({@link Characters#id}) and name.
 */
@Pseudo
@Mixin(targets = "com.breakinblocks.neovitae.api.sigil.effects.DivinationSigilEffect", remap = false)
public abstract class VitaeDivinationMixin {
    @Redirect(method = "showNetworkInfo", require = 0, expect = 0, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/entity/player/Player;getGameProfile()Lcom/mojang/authlib/GameProfile;"))
    private GameProfile exile_compat$characterProfile(Player player) {
        return new GameProfile(Characters.id(player), Characters.name(player));
    }
}
