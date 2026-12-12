package com.cybersicilian.exile.compat.mixin.names;

import com.cybersicilian.exile_core.character.Characters;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * NeoVitae's bound items name their owner as the character ({@link ChosenNameMixin}'s job for an interface). The
 * binding's id is the character's too ({@code vitae.VitaeBindIdMixin}, #2841), and {@link BindingNameMixin} keeps
 * its name refresh on the character's name so the two agree.
 */
@Pseudo
@Mixin(targets = "com.breakinblocks.neovitae.common.item.IBindable", remap = false)
public interface BindableNameMixin {
    @Redirect(method = "bind", require = 0, expect = 0, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/entity/player/Player;getName()Lnet/minecraft/network/chat/Component;"))
    default Component exile_compat$boundName(Player player) {
        return Component.literal(Characters.name(player));
    }
}
