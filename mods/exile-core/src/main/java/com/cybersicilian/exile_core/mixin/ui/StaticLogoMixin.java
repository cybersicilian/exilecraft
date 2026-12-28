package com.cybersicilian.exile_core.mixin.ui;

import com.cybersicilian.exile_core.ui.client.InstalledLabel;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reuse the pack logo when the launcher leaves FancyMenu and Drippy out for this instance. */
@Mixin(LogoRenderer.class)
abstract class StaticLogoMixin {
    @Unique private static final boolean exile$static = "false".equals(System.getProperty("exilecraft.optimize.title"));
    @Unique private static final ResourceLocation exile$logo = ResourceLocation.fromNamespaceAndPath(
            "exile_core", "textures/gui/title/exilecraft_logo.png");
    @Unique private Component exile$label;

    @Inject(method = "renderLogo(Lnet/minecraft/client/gui/GuiGraphics;IFI)V", at = @At("HEAD"),
            cancellable = true, require = 1)
    private void exile$drawLogo(GuiGraphics g, int width, float fade, int top, CallbackInfo ci) {
        if (!exile$static || !(Minecraft.getInstance().screen instanceof TitleScreen)) return;
        ci.cancel();
        int alpha = Math.round(fade * 255);
        if (alpha < 4) return;
        if (exile$label == null) exile$label = InstalledLabel.packLabel();
        var font = Minecraft.getInstance().font;
        int bottom = g.guiHeight() / 4 + 26;
        int h = Math.clamp(bottom - font.lineHeight - 12, 20, 62);
        int w = Math.min(width - 16, h * 1200 / 321);
        int y = Math.max(2, Math.min(top, bottom - h - font.lineHeight - 4));
        RenderSystem.enableBlend();
        try {
            g.setColor(1, 1, 1, fade);
            g.blit(exile$logo, (width - w) / 2, y, 0, 0, w, h, w, h);
        } finally {
            g.setColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
        }
        g.drawCenteredString(font, exile$label, width / 2, y + h + 2, (alpha << 24) | 0xffffff);
    }
}
