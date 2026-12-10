package com.cybersicilian.exile_core.mixin.compat.effortless;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * No Effortless Building line in chat on a player's first join ("Thank you for using Effortless Building! ...";
 * Ian, 2 Dec 2026, #1808). Its switch, {@code showWelcomeMessage}, lives in the per-world
 * {@code <world>/effortlessbuilding/server_config.json}, so the pack cannot ship it in {@code config/}. The build menu
 * key is in the controls list. {@code require = 0} so an Effortless Building update loses the silencing, not the
 * game.
 */
@Pseudo
@Mixin(targets = "neoforge.nl.requios.effortlessbuilding.config.WelcomeMessageStorage", remap = false)
abstract class WelcomeMessageMixin {
    @Inject(method = "showIfNeeded", at = @At("HEAD"), cancellable = true, require = 0)
    private static void exile$noWelcome(ServerPlayer player, CallbackInfo ci) {
        ci.cancel();
    }
}
