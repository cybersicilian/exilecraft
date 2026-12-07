package com.cybersicilian.exile_core.ui.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * The pack's one menu backdrop: the title screen's dusk art, cover-fitted, behind every out-of-game menu that would
 * otherwise draw the panorama (world list, server list, options, the Ledger before a world loads). Vanilla still
 * blurs and dims it on those screens, so they read as the title screen seen through glass. It also keeps Ice and
 * Fire's bestiary-book menu from showing, whatever its config says.
 */
public final class MenuBackdrop {
    /** A 1280x720 copy of pack/config/fancymenu/assets/exilecraft_title.jpg; refresh both together. */
    public static final ResourceLocation ART = ResourceLocation.fromNamespaceAndPath("exile_core", "textures/gui/menu_backdrop.png");
    private static final int ART_W = 1280;
    private static final int ART_H = 720;

    private MenuBackdrop() {}

    public static void draw(GuiGraphics g, int width, int height) {
        float scale = Math.max(width / (float) ART_W, height / (float) ART_H);
        int w = Math.round(ART_W * scale);
        int h = Math.round(ART_H * scale);
        g.blit(ART, (width - w) / 2, (height - h) / 2, w, h, 0f, 0f, ART_W, ART_H, ART_W, ART_H);
    }
}
