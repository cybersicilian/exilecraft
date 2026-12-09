package com.cybersicilian.exile.compat.mixin.names;

import com.cybersicilian.exile_core.character.Characters;
import com.mojang.authlib.GameProfile;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * NeoVitae binds an item on right-click, and rewrites a binding whose name differs from the holder's, by the
 * profile's name. It reads a profile of the account's id with the character's name, so a binding names the
 * character and follows the character played (docs/characters.md § Wherever you are shown). Owners still match by id.
 */
@Pseudo
@Mixin(targets = "com.breakinblocks.neovitae.common.event.CommonEventHandler", remap = false)
public abstract class BindingNameMixin {
    @Redirect(method = "onInteract", require = 0, expect = 0, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/entity/player/Player;getGameProfile()Lcom/mojang/authlib/GameProfile;"))
    private static GameProfile exile_compat$characterProfile(Player player) {
        return new GameProfile(player.getGameProfile().getId(), Characters.name(player));
    }
}
