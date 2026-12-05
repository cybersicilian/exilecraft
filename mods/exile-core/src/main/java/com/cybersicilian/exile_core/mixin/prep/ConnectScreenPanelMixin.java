package com.cybersicilian.exile_core.mixin.prep;

import com.cybersicilian.exile_core.client.prep.WaitPanel;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The connect screen's status ("Connecting to the server...", "Logging in...") as a {@link WaitPanel} in place of a
 * bare line of text; Cancel sits under the panel ({@code ui.client.ConnectCancel}).
 */
@Mixin(ConnectScreen.class)
public abstract class ConnectScreenPanelMixin extends Screen {
    @Unique private long exile$openedAt = System.currentTimeMillis();

    protected ConnectScreenPanelMixin(Component title) {
        super(title);
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;"
            + "drawCenteredString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"))
    private void exile$panel(GuiGraphics g, Font font, Component status, int x, int y, int color, Operation<Void> original) {
        WaitPanel.render(g, font, width, height, status, null, exile$openedAt);
    }
}
