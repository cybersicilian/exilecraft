package com.cybersicilian.exile_core.client.prep;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;

/**
 * Vanilla's "Loading terrain..." screen (joining a world, changing dimension) as a {@link WaitPanel}, so the wait from
 * making a world to standing in it reads as one panel (Ian, 2026-12-02): the title, the shuttle (the client can't know
 * how much terrain is to come, and the screen closes as soon as the player's own chunk is in), the chunks received so
 * far, and the wait. The background stays the screen's own (Seamless Loading Screen's picture, or the portal).
 */
public final class TerrainPanel {
    private static final Component TITLE = Component.literal("Loading terrain");

    private TerrainPanel() {
    }

    /** Draws the panel; {@code openedAt} is when the screen opened, by {@link System#currentTimeMillis()}. */
    public static void render(GuiGraphics g, Font font, int width, int height, long openedAt) {
        WaitPanel.render(g, font, width, height, TITLE, received(), openedAt);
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
