package com.cybersicilian.exile_core.bestiary.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;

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

    private static void column(GuiGraphics g, Font font, List<Note> side, int x, int y, int w, int h, boolean right) {
        List<Note> down = new ArrayList<>(side);
        down.sort(Comparator.comparingDouble(n -> n.at.y));
        int room = h / Math.max(1, down.size());
        for (int i = 0; i < down.size(); i++) {
            Note note = down.get(i);
            List<FormattedCharSequence> lines = font.split(words(note.text), (int) (w / SCALE));
            int tall = Math.round(lines.size() * font.lineHeight * SCALE), ty = y + i * room + Math.max(2, (room - tall) / 2);
            g.pose().pushPose();
            g.pose().translate(x, ty, 0);
            g.pose().scale(SCALE, SCALE, 1f);
            for (int l = 0; l < lines.size(); l++) g.drawString(font, lines.get(l), 0, l * font.lineHeight, INK, false);
            g.pose().popPose();
            leader(g, right ? x - 2 : x + w + 1, ty + 3, note.at);
        }
    }

    /** Level from the note, then up or down to the part, ending in a dot. */
    private static void leader(GuiGraphics g, int from, int y, Vector2f to) {
        int tx = Math.round(to.x), ty = Math.round(to.y), colour = FADED & 0xBBFFFFFF;
        g.hLine(Math.min(from, tx), Math.max(from, tx), y, colour);
        g.vLine(tx, Math.min(y, ty), Math.max(y, ty), colour);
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
