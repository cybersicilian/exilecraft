package com.cybersicilian.exile_core.mixin.prep;

import com.cybersicilian.exile_core.client.prep.TerrainPanel;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The terrain panel (TerrainPanel) in place of vanilla's bare "Loading terrain..." line, on every terrain screen,
 * those other mods register for their dimensions included. The background (Seamless Loading Screen's picture, the
 * portal) stays.
 */
@Mixin(ReceivingLevelScreen.class)
public abstract class ReceivingLevelScreenPanelMixin extends Screen {
    @Shadow @Final private long createdAt;

    protected ReceivingLevelScreenPanelMixin(Component title) {
        super(title);
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;"
            + "drawCenteredString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"))
    private void exile$panel(GuiGraphics g, Font font, Component text, int x, int y, int color, Operation<Void> original) {
        TerrainPanel.render(g, font, width, height, createdAt);
    }
}
