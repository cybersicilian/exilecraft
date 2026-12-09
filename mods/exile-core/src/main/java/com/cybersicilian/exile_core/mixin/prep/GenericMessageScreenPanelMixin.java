package com.cybersicilian.exile_core.mixin.prep;

import com.cybersicilian.exile_core.client.prep.WaitPanel;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.FocusableTextWidget;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla's message screens ("Reading world data...", "Preparing for world creation...", "Saving world") as a
 * {@link WaitPanel} in place of a bare line of text. The text widget stays for narration but isn't drawn; the
 * background (the panorama, or Seamless Loading Screen's picture) stays.
 */
@Mixin(GenericMessageScreen.class)
public abstract class GenericMessageScreenPanelMixin extends Screen {
    @Shadow @Nullable private FocusableTextWidget textWidget;
    @Unique private long exile$openedAt = System.currentTimeMillis();

    protected GenericMessageScreenPanelMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void exile$hideText(CallbackInfo ci) {
        if (textWidget != null) {
            textWidget.visible = false;
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        WaitPanel.render(g, font, width, height, title, null, exile$openedAt);
    }
}
