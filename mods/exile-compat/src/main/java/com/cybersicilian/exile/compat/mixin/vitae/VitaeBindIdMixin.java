package com.cybersicilian.exile.compat.mixin.vitae;

import com.cybersicilian.exile_core.character.Characters;
import java.util.UUID;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * A NeoVitae binding names the character, not the account (#2841, Ian 2026-12-11: per character): {@code IBindable.bind}
 * keys the binding by {@link Characters#id}, so a bound item draws on its own character's soul network
 * ({@link VitaeNetworkMixin}). The right-click binding is {@code names.BindingNameMixin}'s, which hands NeoVitae the
 * character's id and name together.
 */
@Pseudo
@Mixin(targets = "com.breakinblocks.neovitae.common.item.IBindable", remap = false)
public interface VitaeBindIdMixin {
    @Redirect(method = "bind", require = 0, expect = 0, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/entity/player/Player;getUUID()Ljava/util/UUID;"))
    default UUID exile_compat$characterId(Player player) {
        return Characters.id(player);
    }
}
