package com.cybersicilian.exile_core.mixin.compat.firstaid.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * First Aid New's status layer ({@code firstaid:status_overlay}) without its words (#283; no-words HUD rule,
 * docs/feedback.md). Its vignettes, the death-danger overlay and the give-up and self-defibrillation bars stay; the
 * downed player's lines ("unconscious", "death in N s", "recovering", "waiting for rescue", the rescue help and the
 * give-up hint) and the bars' captions go. The countdown shows on the HUD plate instead, as the figure's torso draining
 * ({@code body/client/BodyClient#downed}). The rescuer's prompt ({@code renderRescuePrompt}) keeps its words: it is
 * how another player learns they can help. Applied only with First Aid ({@code CompatMixinPlugin}); {@code require = 0}
 * so a First Aid update loses the silencing, not the game.
 */
@Mixin(targets = "ichttt.mods.firstaid.client.StatusEffectLayer")
abstract class StatusTextMixin {
    private static final String CENTRED =
            "Lnet/minecraft/client/gui/GuiGraphics;drawCenteredString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V";

    @Redirect(method = "render", require = 0, at = @At(value = "INVOKE", target = CENTRED))
    private void exile$noWords(GuiGraphics g, Font font, Component text, int x, int y, int colour) {}

    /** The bars' captions; these two are static, so their redirect is too. */
    @Redirect(method = {"renderGiveUpProgress", "renderSelfDefibProgress"}, require = 0, at = @At(value = "INVOKE", target = CENTRED))
    private static void exile$noCaptions(GuiGraphics g, Font font, Component text, int x, int y, int colour) {}

    @Inject(method = "drawCenteredLines", at = @At("HEAD"), cancellable = true, require = 0)
    private static void exile$noLines(GuiGraphics g, Minecraft mc, Component[] lines, int x, int y, int width, int colour,
                                      CallbackInfoReturnable<Integer> ci) {
        ci.setReturnValue(y);
    }
}
