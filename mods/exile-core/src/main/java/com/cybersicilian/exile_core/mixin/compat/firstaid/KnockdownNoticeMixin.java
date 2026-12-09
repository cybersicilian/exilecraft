package com.cybersicilian.exile_core.mixin.compat.firstaid;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * No First Aid "Knockdown Rules" screen ("I understand") when a character spawns in, or when an operator changes the
 * rule (Ian, 2026-12-09: no popups at spawn-in). First Aid sends it on every login until the player acknowledges it,
 * and has no setting for it. The rule itself is unchanged and still set in {@code firstaid-server.toml}. Applied only
 * with First Aid ({@code CompatMixinPlugin}); {@code require = 0} so a First Aid update loses the silencing, not the
 * game.
 */
@Mixin(targets = "ichttt.mods.firstaid.common.KnockdownNotices", remap = false)
abstract class KnockdownNoticeMixin {
    @Inject(method = "onLogin", at = @At("HEAD"), cancellable = true, require = 0)
    private static void exile$noNoticeOnLogin(CallbackInfo ci) { ci.cancel(); }

    @Inject(method = "broadcastIfChanged", at = @At("HEAD"), cancellable = true, require = 0)
    private static void exile$noNoticeOnChange(CallbackInfo ci) { ci.cancel(); }
}
