package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.cue.client.ActionBar;
import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The pack has no action-bar text (docs/feedback.md): every overlay message, from any mod, is dropped here on the
 * client and its key logged once ({@link ActionBar}), so a playthrough lists what third-party mods tried to say.
 */
@Mixin(Gui.class)
abstract class ActionBarMixin {
    @Inject(method = "setOverlayMessage", at = @At("HEAD"), cancellable = true)
    private void exile$noActionBar(Component message, boolean animateColor, CallbackInfo ci) {
        ActionBar.dropped(message);
        ci.cancel();
    }
}
