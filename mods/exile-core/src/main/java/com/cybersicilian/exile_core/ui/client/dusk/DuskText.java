package com.cybersicilian.exile_core.ui.client.dusk;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Labels over a dusk panel. Screens write their titles in vanilla's dark grey, which a dusk panel would swallow, so
 * while a screen draws and the last panel it put down is dusk ({@link DuskTextures}), a dark grey label without a
 * shadow becomes cream and a middling one muted. A screen that draws its own light panel keeps its dark text.
 */
public final class DuskText {
    /** A drawn texture at least this big is the panel what follows is written on. */
    private static final int PANEL_W = 80, PANEL_H = 30;
    private static boolean screen, dusk;

    private DuskText() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Render.Pre e) -> {
            screen = true;
            dusk = false;
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Render.Post e) -> screen = false);
    }

    /** A texture or sprite was drawn at this size on the screen. */
    public static void drawn(ResourceLocation id, int w, int h) {
        if (screen && w >= PANEL_W && h >= PANEL_H) dusk = DuskTextures.isDusk(id);
    }

    /** A plain fill was drawn: a light one is a page of its own. */
    public static void filled(int w, int h, int argb) {
        if (!screen || !dusk || w < PANEL_W || h < PANEL_H || argb >>> 24 < 0xC0) return;
        if (luminance(argb) > 0x70) dusk = false;
    }

    /** The colour to write a label in. */
    public static int colour(int argb, boolean shadow) {
        if (!screen || !dusk || shadow) return argb;
        int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        if (Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) > 12) return argb;
        int lum = luminance(argb);
        if (lum >= 0xA4) return argb;
        return argb & 0xFF000000 | (lum < 0x68 ? Dusk.TEXT : Dusk.MUTED);
    }

    private static int luminance(int argb) {
        return ((argb >> 16 & 255) * 3 + (argb >> 8 & 255) * 6 + (argb & 255)) / 10;
    }
}
