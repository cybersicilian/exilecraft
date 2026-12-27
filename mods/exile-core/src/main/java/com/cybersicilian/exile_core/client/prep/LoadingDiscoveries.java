package com.cybersicilian.exile_core.client.prep;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** One reading interval across successive screens. These public leads never touch a character's Diary. */
final class LoadingDiscoveries {
    private static final long READ_MS = 12_000;
    private static final int GAP = 6;
    private static final int INSET = 6;
    private static final List<String> LINES = read();
    private static int index;
    private static long since = -1;
    private static int lastWidth = -1;
    private static List<FormattedCharSequence> wrapped = List.of();

    private LoadingDiscoveries() {}

    private static List<String> read() {
        try (InputStream in = LoadingDiscoveries.class.getResourceAsStream("/assets/exile_core/lore/loading_discoveries.txt")) {
            if (in == null) return List.of();
            var lines = new ArrayList<>(new String(in.readAllBytes(), StandardCharsets.UTF_8)
                    .lines().map(String::strip).filter(s -> !s.isEmpty()).distinct().toList());
            Collections.shuffle(lines);
            return lines;
        } catch (IOException ignored) {
            return List.of();
        }
    }

    /** Use the free side of the panel. Connect keeps the lower side for Cancel. */
    static void draw(GuiGraphics g, Font font, int x, int w, int edge, int height, boolean above) {
        if (LINES.isEmpty() || w <= 0) return;
        long now = Util.getMillis();
        if (since < 0 || now - since >= READ_MS) {
            if (since >= 0) index = (index + 1) % LINES.size();
            since = now;
            lastWidth = -1;
        }
        if (lastWidth != w) {
            wrapped = font.split(Component.literal(LINES.get(index)), w);
            lastWidth = w;
        }
        int step = font.lineHeight + 1;
        int h = 2 * INSET + wrapped.size() * step - 1;
        int top = above ? edge - GAP - h : edge + GAP;
        if (top < 4 || top + h > height - 4) return;
        LoadPanel.frame(g, x, top, w, h);
        int y = top + INSET;
        for (FormattedCharSequence line : wrapped) {
            g.drawString(font, line, x + (w - font.width(line)) / 2, y, LoadPanel.PAPER, true);
            y += step;
        }
    }
}
