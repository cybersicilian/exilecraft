package com.cybersicilian.exile_core.scene.client;

import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * The one letterbox every cinematic draws: thin bars, and a name standing on the lower one. A boss's reveal draws the
 * thick {@link #INTRO} bars instead, with its {@link IntroCard}.
 */
public final class Letterbox {
    /** One bar's share of the screen's height: the thin bars every cinematic shares, and a boss intro's. */
    public static final double THIN = 0.05, INTRO = 0.12;
    private static final float TITLE_SCALE = 1.5F;
    private static final int GAP = 3, TITLE = 0xFFD27A, SMALL = 0xB8B0A0;

    private Letterbox() {}

    /** Draws the thin bars {@code in} (0 to 1) of the way in and returns one bar's height (0 when they are out). */
    public static int bars(GuiGraphics g, double in) { return bars(g, in, THIN); }

    /** Draws bars of {@code share} of the screen's height each, {@code in} (0 to 1) of the way in; returns one's height. */
    public static int bars(GuiGraphics g, double in, double share) {
        int bar = (int) Math.round(g.guiHeight() * share * in);
        if (bar <= 0) return 0;
        g.fill(0, 0, g.guiWidth(), bar, 0xFF000000);
        g.fill(0, g.guiHeight() - bar, g.guiWidth(), g.guiHeight(), 0xFF000000);
        return bar;
    }

    /** A title just above the lower bar, with a small line over or under it; {@code fade} is 0 to 1. */
    public static void caption(GuiGraphics g, int bar, double fade, @Nullable Component over, Component title,
            @Nullable Component under) {
        int alpha = (int) (255 * fade) << 24;
        if ((alpha >>> 24) < 8) return;
        Font font = Minecraft.getInstance().font;
        int x = g.guiWidth() / 2, y = g.guiHeight() - bar - GAP;
        if (under != null) {
            y -= font.lineHeight;
            g.drawCenteredString(font, under, x, y, SMALL | alpha);
            y -= GAP;
        }
        y -= Math.round(font.lineHeight * TITLE_SCALE);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(TITLE_SCALE, TITLE_SCALE, 1.0F);
        g.drawCenteredString(font, title, 0, 0, TITLE | alpha);
        g.pose().popPose();
        if (over != null) g.drawCenteredString(font, over, x, y - GAP - font.lineHeight, SMALL | alpha);
    }
}
