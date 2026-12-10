package com.cybersicilian.exile_core.mixin.character;

import com.cybersicilian.exile_core.character.Characters;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** A signed book's author is the character. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class BookAuthorMixin {
    @Redirect(method = "signBook", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;getName()Lnet/minecraft/network/chat/Component;"))
    private Component exile$author(ServerPlayer player) { return Component.literal(Characters.name(player)); }
}
