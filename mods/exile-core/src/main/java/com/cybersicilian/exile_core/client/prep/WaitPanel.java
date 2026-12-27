package com.cybersicilian.exile_core.client.prep;

import static com.cybersicilian.exile_core.client.prep.LoadPanel.BIG;
import static com.cybersicilian.exile_core.client.prep.LoadPanel.DIM;
import static com.cybersicilian.exile_core.client.prep.LoadPanel.FAINT;
import static com.cybersicilian.exile_core.client.prep.LoadPanel.PAD;
import static com.cybersicilian.exile_core.client.prep.LoadPanel.PAPER;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * A wait the game can't count, in the loading screens' look ({@link LoadPanel}): the title, a shuttle crossing the bar,
 * a detail line when there is one, and the time waited. Vanilla's plain waits draw through it, so every screen from
 * the world list to standing in the world reads as one panel: the terrain screen ({@link TerrainPanel}), the message
 * screens ("Reading world data", "Saving world") and the connect screen.
 */
public final class WaitPanel {
    private static final int GAP = 8;
    private static final int LINE = 10;
    /** A one-line title at full size, for {@link #bottom}. */
    private static final int ONE_LINE = LoadPanel.titleHeight(1.5f);

    private WaitPanel() {
    }

    /** Draws the panel; {@code openedAt} is when the wait began, by {@link System#currentTimeMillis()}. */
    public static void render(GuiGraphics g, Font font, int width, int height, Component title, @Nullable String detail,
            long openedAt) {
        int w = LoadPanel.width(width);
        int x = (width - w) / 2;
        Component text = Component.literal(plain(title));
        float scale = LoadPanel.titleScale(font, text, w);
        List<FormattedCharSequence> wrapped = scale < 1 ? font.split(text, w) : List.of();
        int titleH = wrapped.isEmpty() ? LoadPanel.titleHeight(scale) : wrapped.size() * LINE - 1;
        int h = height(titleH, detail != null);
        int y = LoadPanel.top(height, h);
        LoadPanel.frame(g, x, y, w, h);
        LoadingDiscoveries.draw(g, font, x, w, y, height, true);
        int cy = y + PAD;

        if (wrapped.isEmpty()) {
            LoadPanel.title(g, font, text, x, cy, w, scale);
        } else {
            for (int i = 0; i < wrapped.size(); i++) {
                FormattedCharSequence line = wrapped.get(i);
                g.drawString(font, line, x + (w - font.width(line)) / 2, cy + i * LINE, PAPER, true);
            }
        }
        cy += titleH + GAP;
        LoadPanel.shuttle(g, x, cy, w, BIG);
        cy += BIG + 6;
        if (detail != null) {
            g.drawCenteredString(font, font.plainSubstrByWidth(detail, w), x + w / 2, cy, DIM);
            cy += 9 + GAP;
        }
        g.drawCenteredString(font, LoadPanel.clock(System.currentTimeMillis() - openedAt), x + w / 2, cy, FAINT);
    }

    /** The panel's bottom edge for a one-line title and no detail, for placing a button under it. */
    public static int bottom(int screenHeight) {
        int h = height(ONE_LINE, false);
        return LoadPanel.top(screenHeight, h) + h;
    }

    private static int height(int titleH, boolean detail) {
        return PAD + titleH + GAP + BIG + 6 + (detail ? 9 + GAP : 0) + 9 + PAD - 2;
    }

    /** The title without vanilla's trailing ellipsis: the shuttle already says the work goes on. */
    private static String plain(Component title) {
        return title.getString().strip().replaceFirst("(\\.\\.\\.|…)$", "").strip();
    }
}
