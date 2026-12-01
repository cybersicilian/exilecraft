package com.cybersicilian.exile_core.mixin.compat.irons.client;

import com.cybersicilian.exile_core.hud.client.Bezel;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Iron's spell wheel ({@code irons_spellbooks:spell_wheel}) in the UI kit, with no words or numbers (#340): the
 * selected spell's name, level, mana cost and stats and their dark backing go, so the wheel is the spells' own icons
 * in a ring of dark leather wedges, the hovered wedge lit brass, ruled in bright brass. Its icon frames and cooldown
 * fill are Iron's {@code icons.png}, recoloured by {@code tools/gui/kit_textures.py}. Exact figures are the spell's
 * tooltip in the spellbook. Applied only with Iron's ({@code CompatMixinPlugin}); {@code require = 0} so an Iron's
 * update loses the restyle, not the game.
 */
@Mixin(targets = "io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay")
abstract class SpellWheelKitMixin {
    private static final String DRAW_STRING =
            "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I";

    @Shadow @Final private Vector4f lineColor;
    @Shadow @Final private Vector4f radialButtonColor;
    @Shadow @Final private Vector4f highlightColor;

    @Inject(method = "<init>", at = @At("RETURN"), require = 0)
    private void exile$kitColours(CallbackInfo ci) {
        exile$set(lineColor, Bezel.BRASS_HI, 1.0F);
        exile$set(radialButtonColor, 0xFF3A2A1C, 0.75F);   // dark leather, the kit's slot-well shadow
        exile$set(highlightColor, Bezel.BRASS, 0.8F);
    }

    private static void exile$set(Vector4f v, int argb, float alpha) {
        v.set((argb >> 16 & 0xFF) / 255F, (argb >> 8 & 0xFF) / 255F, (argb & 0xFF) / 255F, alpha);
    }

    @Redirect(method = "render", require = 0, at = @At(value = "INVOKE", target = DRAW_STRING))
    private int exile$noWords(GuiGraphics g, Font font, Component text, int x, int y, int colour, boolean shadow) {
        return 0;
    }

    @Inject(method = "drawTextBackground", at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$noTextBacking(GuiGraphics g, float cx, float cy, float yOffset, int margin, int height,
                                     CallbackInfo ci) {
        ci.cancel();
    }
}
