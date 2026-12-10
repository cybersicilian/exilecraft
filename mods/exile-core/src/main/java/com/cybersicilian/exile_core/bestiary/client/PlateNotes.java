package com.cybersicilian.exile_core.bestiary.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Vector2f;

/** The notes round a sketch: each a learned term and a remark, joined by a line to the point of the figure it is about. */
final class PlateNotes {
    private static final float SCALE = 0.75f;
    private static final int BETWEEN = 4, EDGE = PAPER & 0xC0FFFFFF;

    /** {@code text}: "Term: remark." */
    record Note(String text, Vector2f at) {}

    private PlateNotes() {}

    /**
     * Writes the notes down both sides of the plate {@code x, y, w, h}, whose figure stands in the middle {@code figureW},
     * half on each side as their points lie.
     */
    static void draw(GuiGraphics g, Font font, List<Note> notes, int x, int y, int w, int h, int figureW) {
        List<Note> byX = new ArrayList<>(notes);
        byX.sort(Comparator.comparingDouble(n -> n.at.x));
        int left = (byX.size() + 1) / 2, side = (w - figureW) / 2 - 4;
        column(g, font, byX.subList(0, left), x + 3, y, side, h, false);
        column(g, font, byX.subList(left, byX.size()), x + w - 3 - side, y, side, h, true);
    }

    /** Each note beside the point it is about, moved only as far as its neighbours push it. */
    private static void column(GuiGraphics g, Font font, List<Note> side, int x, int y, int w, int h, boolean right) {
        List<Note> down = new ArrayList<>(side);
        down.sort(Comparator.comparingDouble(n -> n.at.y));
        int n = down.size();
        List<List<FormattedCharSequence>> lines = new ArrayList<>();
        int[] tall = new int[n], top = new int[n];
        for (int i = 0, from = y + 2; i < n; i++) {
            lines.add(font.split(words(down.get(i).text), (int) (w / SCALE)));
            tall[i] = Math.round(lines.get(i).size() * font.lineHeight * SCALE);
            top[i] = Math.max(from, Math.round(down.get(i).at.y) - 3);
            from = top[i] + tall[i] + BETWEEN;
        }
        for (int i = n - 1, to = y + h - 2; i >= 0; i--) {
            top[i] = Math.max(y + 2, Math.min(top[i], to - tall[i]));
            to = top[i] - BETWEEN;
        }
        for (int i = 0; i < n; i++) leader(g, right ? x - 2 : x + w + 1, top[i] + 3, down.get(i).at);
        for (int i = 0; i < n; i++) {
            g.pose().pushPose();
            g.pose().translate(x, top[i], 0);
            g.pose().scale(SCALE, SCALE, 1f);
            for (int l = 0; l < lines.get(i).size(); l++) g.drawString(font, lines.get(i).get(l), 0, l * font.lineHeight, INK, false);
            g.pose().popPose();
        }
    }

    /** Level from the note, then up or down to the part, ending in a dot; edged in paper, so it reads over the hatching. */
    private static void leader(GuiGraphics g, int from, int y, Vector2f to) {
        int tx = Math.round(to.x), ty = Math.round(to.y), x0 = Math.min(from, tx), x1 = Math.max(from, tx), y0 = Math.min(y, ty), y1 = Math.max(y, ty);
        g.fill(x0, y - 1, x1 + 1, y + 2, EDGE);
        g.fill(tx - 1, y0, tx + 2, y1 + 1, EDGE);
        g.fill(tx - 2, ty - 2, tx + 3, ty + 3, EDGE);
        g.hLine(x0, x1, y, INK);
        g.vLine(tx, y0, y1, INK);
        g.fill(tx - 1, ty - 1, tx + 2, ty + 2, INK);
    }

    /** The term in italics, then the remark. */
    private static Component words(String text) {
        int cut = text.indexOf(": ");
        if (cut < 0) return Component.literal(text);
        return Component.literal(text.substring(0, cut + 1)).withStyle(ChatFormatting.ITALIC).append(Component.literal(text.substring(cut + 1))
                .withStyle(s -> s.withItalic(false)));
    }
}
