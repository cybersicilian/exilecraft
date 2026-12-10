package com.cybersicilian.exile_core.mixin.character;

import com.cybersicilian.exile_core.character.Characters;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The signing page names the character as author. */
@Mixin(BookEditScreen.class)
public abstract class BookEditAuthorMixin {
    @Redirect(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;getName()Lnet/minecraft/network/chat/Component;"))
    private Component exile$author(Player player) { return Component.literal(Characters.name(player)); }
}
