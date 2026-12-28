package com.cybersicilian.exile_core.mixin.ui;

import com.cybersicilian.exile_core.ui.client.TitleFooter;
import com.cybersicilian.exile_core.ui.client.InstalledLabel;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** FancyMenu already collects the live, localized branding in display order. Give it one pack row. */
@Pseudo
@Mixin(targets = "de.keksuccino.fancymenu.util.rendering.ui.widget.BrandingRenderer", remap = false)
abstract class TitleBrandingMixin {
    @Shadow @Final private Font font;
    @Shadow private List<Component> lines;
    @Shadow private float opacity;
    @Unique private Component exile$version;

    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;II)V", at = @At("HEAD"),
            cancellable = true, require = 0)
    private void exile$footer(GuiGraphics g, int x, int y, CallbackInfo ci) {
        ci.cancel();
        int alpha = Math.round(255 * opacity);
        if (alpha < 4) return; // Minecraft treats near-zero text alpha as opaque.
        if (exile$version == null) exile$version = InstalledLabel.packLabel();
        int widest = font.width(exile$version);
        for (Component line : lines) widest = Math.max(widest, font.width(line));
        TitleFooter box = TitleFooter.fit(g.guiWidth(), g.guiHeight(), lines.size() + 1, widest, font.lineHeight);
        int color = (alpha << 24) | 0xffffff;
        g.setColor(1, 1, 1, 1);
        g.pose().pushPose();
        try {
            g.pose().translate(box.left(), box.top(), 0);
            g.pose().scale(box.scale(), box.scale(), 1);
            g.drawString(font, exile$version, 0, 0, color);
            for (int i = 0; i < lines.size(); i++) {
                g.drawString(font, lines.get(i), 0, (i + 1) * box.pitch(), color);
            }
        } finally {
            g.pose().popPose();
        }
    }
}
