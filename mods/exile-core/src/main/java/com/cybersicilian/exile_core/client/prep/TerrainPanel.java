package com.cybersicilian.exile_core.client.prep;

import static com.cybersicilian.exile_core.client.prep.LoadPanel.BIG;
import static com.cybersicilian.exile_core.client.prep.LoadPanel.DIM;
import static com.cybersicilian.exile_core.client.prep.LoadPanel.FAINT;
import static com.cybersicilian.exile_core.client.prep.LoadPanel.PAD;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;

/**
 * Vanilla's "Loading terrain..." screen (joining a world, changing dimension) in {@link PrepPanel}'s look, so the wait
 * from making a world to standing in it reads as one panel (Ian, 2026-12-02): the title, a bar whose shuttle crosses
 * it (the client can't know how much terrain is to come, and the screen closes as soon as the player's own chunk is
 * in), the chunks received so far, and the wait. The background stays the screen's own (Seamless Loading Screen's
 * picture, or the portal).
 */
public final class TerrainPanel {
    private static final Component TITLE = Component.literal("Loading terrain");

    private TerrainPanel() {
    }

    /** Draws the panel; {@code openedAt} is when the screen opened, by {@link System#currentTimeMillis()}. */
    public static void render(GuiGraphics g, Font font, int width, int height, long openedAt) {
        int w = LoadPanel.width(width);
        int x = (width - w) / 2;
        float scale = LoadPanel.titleScale(font, TITLE, w);
        int titleH = LoadPanel.titleHeight(scale);
        int h = PAD + titleH + 8 + BIG + 6 + 9 + 8 + 9 + PAD - 2;
        int y = LoadPanel.top(height, h);
        LoadPanel.frame(g, x, y, w, h);
        int cy = y + PAD;

        LoadPanel.title(g, font, TITLE, x, cy, w, scale);
        cy += titleH + 8;
        LoadPanel.shuttle(g, x, cy, w, BIG);
        cy += BIG + 6;
        g.drawCenteredString(font, received(), x + w / 2, cy, DIM);
        cy += 9 + 8;
        g.drawCenteredString(font, LoadPanel.clock(System.currentTimeMillis() - openedAt), x + w / 2, cy, FAINT);
    }

    /** "412 chunks received", or that the server hasn't sent any yet. */
    private static String received() {
        ClientLevel level = Minecraft.getInstance().level;
        int n = level == null ? 0 : level.getChunkSource().getLoadedChunksCount();
        if (n == 0) {
            return "Waiting for the server";
        }
        return String.format(Locale.ROOT, "%,d chunk%s received", n, n == 1 ? "" : "s");
    }
}
