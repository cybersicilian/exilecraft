package com.cybersicilian.exile_core.mixin.compat.firstaid.client;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * No First Aid New line in chat on every join ("Press H to open the health UI ... Tinnitus settings: /firstaid
 * tinnitus"; Ian, 2 Dec 2026). Its login handler has no setting for it. The key is in the controls list and the
 * tinnitus settings in First Aid's client config. The operator's command list is off in {@code firstaid-server.toml}.
 * Applied only with First Aid ({@code CompatMixinPlugin}); {@code require = 0} so a First Aid update loses the
 * silencing, not the game.
 */
@Mixin(targets = "ichttt.mods.firstaid.client.ClientEventHandler")
abstract class LoginTipMixin {
    @Redirect(method = "onLogin", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;displayClientMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private static void exile$noLoginTip(LocalPlayer player, Component text, boolean overlay) {}
}
