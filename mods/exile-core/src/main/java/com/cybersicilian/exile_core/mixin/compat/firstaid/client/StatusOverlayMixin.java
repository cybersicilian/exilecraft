package com.cybersicilian.exile_core.mixin.compat.firstaid.client;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import ichttt.mods.firstaid.client.PainVisualEffectsController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * First Aid New without its overlays (Ian, 7 Dec 2026: "keep everything except the overlays"). Its status layer
 * ({@code firstaid:status_overlay}) draws nothing over the screen any more: no pain, adrenaline or tinnitus vignettes,
 * no red pulse or pale rim ({@code PainVisualEffectsController.renderOverlay}), no death-danger tint, no dimming while
 * downed, no give-up or self-defibrillation bar. The HUD plate's figure already shows the body, the downed countdown
 * and the medicines ({@code body/client/BodyClient}); its body overlay ({@code firstaid:hud_overlay}) is hidden by
 * {@code hud/client/HudPlate.HIDDEN}. What stays is the rescuer's prompt ({@code renderRescuePrompt}), how another
 * player learns a downed friend can be helped. The screen effects that aren't drawn on the GUI (pain blur, the
 * medicines' colour, the narrowed view, muffled sound) stay too, all but the wobble ({@code AdrenalineFeedbackMixin}).
 * Everything First Aid does (parts, knockdown, medicines, rescue) is untouched. Applied only with First Aid
 * ({@code CompatMixinPlugin}); {@code require = 0} so a First Aid update brings an overlay back, not a crash.
 */
@Mixin(targets = "ichttt.mods.firstaid.client.StatusEffectLayer")
abstract class StatusOverlayMixin {
    private static final String LAYER = "Lichttt/mods/firstaid/client/StatusEffectLayer;";

    @WrapWithCondition(method = "render", require = 0,
            at = @At(value = "INVOKE", target = LAYER + "renderVignette(Lnet/minecraft/client/gui/GuiGraphics;IIIIIFI)V"))
    private boolean exile$noVignette(GuiGraphics g, int w, int h, int r, int gr, int b, float strength, int thickness) {
        return false;
    }

    @WrapWithCondition(method = "render", require = 0, at = @At(value = "INVOKE",
            target = "Lichttt/mods/firstaid/client/PainVisualEffectsController;renderOverlay(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
    private boolean exile$noEdges(PainVisualEffectsController controller, GuiGraphics g, int w, int h, float partial) {
        return false;
    }

    @WrapWithCondition(method = "render", require = 0,
            at = @At(value = "INVOKE", target = LAYER + "renderDeathDangerOverlay(Lnet/minecraft/client/gui/GuiGraphics;IIFF)V"))
    private boolean exile$noDeathDanger(GuiGraphics g, int w, int h, float danger, float partial) {
        return false;
    }

    /** The dimming fill behind a downed player's view; the layer's only direct fill. */
    @WrapWithCondition(method = "render", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;fill(IIIII)V"))
    private boolean exile$noDimming(GuiGraphics g, int x0, int y0, int x1, int y1, int colour) {
        return false;
    }

    @WrapWithCondition(method = "render", require = 0, at = @At(value = "INVOKE",
            target = LAYER + "renderGiveUpProgress(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/Minecraft;IIF)V"))
    private boolean exile$noGiveUpBar(GuiGraphics g, Minecraft mc, int x, int y, float partial) {
        return false;
    }

    /** Returns where the bar would have ended: nothing drawn, so where it would have started. */
    @Redirect(method = "render", require = 0, at = @At(value = "INVOKE",
            target = LAYER + "renderSelfDefibProgress(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/Minecraft;IIF)I"))
    private int exile$noSelfDefibBar(GuiGraphics g, Minecraft mc, int x, int y, float partial) {
        return y;
    }
}
