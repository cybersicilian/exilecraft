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
 * profile's id and name. It reads a profile of the character's id and name (docs/characters.md § Wherever you are
 * shown), so a binding names the character and keys their own soul network (#2841, Ian 2026-12-11: per character;
 * {@code vitae.VitaeNetworkMixin}). A binding made before that names the account; NeoVitae leaves it be, and while the
 * account plays its network is the character's.
 */
@Pseudo
@Mixin(targets = "com.breakinblocks.neovitae.common.event.CommonEventHandler", remap = false)
public abstract class BindingNameMixin {
    @Redirect(method = "onInteract", require = 0, expect = 0, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/entity/player/Player;getGameProfile()Lcom/mojang/authlib/GameProfile;"))
    private static GameProfile exile_compat$characterProfile(Player player) {
        return new GameProfile(Characters.id(player), Characters.name(player));
    }
}
