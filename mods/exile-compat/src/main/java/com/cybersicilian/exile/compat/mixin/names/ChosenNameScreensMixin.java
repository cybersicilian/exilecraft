package com.cybersicilian.exile.compat.mixin.names;

import com.cybersicilian.exile_core.character.Characters;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** {@link ChosenNameMixin} for the screens that show you as a book's or note's author before it is signed. */
@Pseudo
@Mixin(targets = {
        "io.github.mortuusars.scholar.client.gui.screen.BookSigningScreen",
        "alabaster.crabbersdelight.client.gui.NoteBlockEditScreen",
        "alabaster.crabbersdelight.client.gui.NoteScreen",
        "net.satisfy.candlelight.client.gui.NoteGui"
}, remap = false)
public abstract class ChosenNameScreensMixin {
    @Redirect(method = "*", require = 0, expect = 0, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/entity/player/Player;getName()Lnet/minecraft/network/chat/Component;"))
    private static Component exile_compat$chosenName(Player player) { return Component.literal(Characters.name(player)); }

    @Redirect(method = "*", require = 0, expect = 0, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/client/player/LocalPlayer;getName()Lnet/minecraft/network/chat/Component;"))
    private static Component exile_compat$chosenLocalName(LocalPlayer player) { return Component.literal(Characters.name(player)); }
}
