package com.cybersicilian.exile_core.character.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_SHADE;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * The choices in the creation sheet's left column, drawn from the top each frame: words that are on or off, colour
 * swatches and picture cells, each wrapped to the column, the whole scrolled. A choice does what it does when clicked
 * and is named in {@link #hovered} while the pointer is on it.
 */
final class ChoiceRows {
    private static final int WORD_H = 14, SWATCH = 10, GAP = 3;

    /** A choice: its name, whether it is the one picked, and what picking it does. */
    record Choice(Component name, boolean on, Runnable pick) {}

    /** A choice shown as a colour. */
    record Colour(Choice choice, int rgb) {}

    /** A choice shown as a picture. */
    record Picture(Choice choice, Painter painter) {}

    @FunctionalInterface
    interface Painter {
        void paint(GuiGraphics g, int x, int y, int w, int h);
    }

    private record Hit(int x0, int y0, int x1, int y1, Choice choice) {
        boolean over(double mx, double my) { return mx >= x0 && mx < x1 && my >= y0 && my < y1; }
    }

    private final List<Hit> hits = new ArrayList<>();
    private int x, y, w, h;
    private GuiGraphics g;
    private Font font;
    private int mx, my;
    /** Where the next row goes, and how far the column is scrolled. */
    private int at, scroll;
    /** The choice under the pointer, named, or null. */
    @Nullable Component hovered;

    void place(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    void begin(GuiGraphics g, Font font, int mx, int my) {
        this.g = g;
        this.font = font;
        this.mx = mx;
        this.my = my;
        hits.clear();
        hovered = null;
        at = y - scroll;
        g.enableScissor(x - 2, y - 2, x + w + 2, y + h);
    }

    void end() {
        g.disableScissor();
        int content = at + scroll - y, most = Math.max(0, content - h);
        scroll = Math.min(scroll, most);
        if (most > 0) {   // a thin rule shows where in the column the page is
            int barH = Math.max(6, h * h / content), barY = y + (h - barH) * scroll / most;
            g.fill(x + w + 2, barY, x + w + 4, barY + barH, PAPER_EDGE);
        }
        if (inside(mx, my)) for (Hit hit : hits) if (hit.over(mx, my)) hovered = hit.choice.name();
    }

    /** Back to the top: the column shows something else. */
    void top() { scroll = 0; }

    void gap(int by) { at += by; }

    /** A paragraph. */
    void text(Component text) {
        for (var line : font.split(text, w)) {
            g.drawString(font, line, x, at, FADED, false);
            at += 10;
        }
        at += 2;
    }

    /** A row's name, with what is picked in it. */
    void label(Component name, Component value) {
        g.drawString(font, name, x, at + 2, INK, false);
        String v = font.plainSubstrByWidth(value.getString(), w - font.width(name) - 6);
        g.drawString(font, v, x + w - font.width(v), at + 2, FADED, false);
        at += 13;
    }

    /** Words, ruled like the Ledger's tabs. */
    void words(List<Choice> choices) {
        int cx = x;
        for (Choice c : choices) {
            int cw = font.width(c.name()) + 8;
            if (cx > x && cx + cw > x + w) {
                cx = x;
                at += WORD_H + 2;
            }
            boolean over = hit(cx, at, cw, WORD_H, c);
            g.fill(cx, at, cx + cw, at + WORD_H, PAPER_EDGE);
            g.fill(cx + 1, at + 1, cx + cw - 1, at + WORD_H - 1, c.on() || over ? PAPER_SHADE : PAPER);
            if (c.on()) g.fill(cx + 1, at + WORD_H - 2, cx + cw - 1, at + WORD_H - 1, GOLD);
            g.drawString(font, c.name(), cx + 4, at + 3, INK, false);
            cx += cw + GAP;
        }
        at += WORD_H + 4;
    }

    void colours(List<Colour> colours) {
        int perRow = Math.max(1, (w + GAP) / (SWATCH + GAP));
        for (int i = 0; i < colours.size(); i++) {
            Colour c = colours.get(i);
            int sx = x + 1 + (i % perRow) * (SWATCH + GAP), sy = at + 1 + (i / perRow) * (SWATCH + GAP);
            boolean over = hit(sx, sy, SWATCH, SWATCH, c.choice);
            g.fill(sx - 1, sy - 1, sx + SWATCH + 1, sy + SWATCH + 1, c.choice.on() ? GOLD : over ? INK : PAPER_EDGE);
            g.fill(sx, sy, sx + SWATCH, sy + SWATCH, 0xFF000000 | c.rgb);
        }
        at += rows(colours.size(), perRow) * (SWATCH + GAP) + 4;
    }

    /** Only ask for pictures in rows intersecting the viewport; all rows still contribute to the scroll height. */
    void pictures(int cw, int ch, int count, IntFunction<Picture> picture) {
        int perRow = Math.max(1, (w + GAP) / (cw + GAP));
        int stride = ch + GAP;
        int firstRow = Math.max(0, Math.floorDiv(y - at - ch, stride) + 1);
        int lastRow = Math.min(rows(count, perRow), Math.floorDiv(y + h - 1 - at, stride) + 1);
        int end = Math.min(count, lastRow * perRow);
        for (int i = firstRow * perRow; i < end; i++) {
            Picture p = picture.apply(i);
            int px = x + (i % perRow) * (cw + GAP), py = at + (i / perRow) * stride;
            boolean over = hit(px, py, cw, ch, p.choice);
            g.fill(px, py, px + cw, py + ch, p.choice.on() ? GOLD : PAPER_EDGE);
            g.fill(px + 1, py + 1, px + cw - 1, py + ch - 1, p.choice.on() || over ? PAPER_SHADE : PAPER);
            p.painter.paint(g, px + 1, py + 1, cw - 2, ch - 2);
        }
        at += rows(count, perRow) * stride + 2;
    }

    private static int rows(int n, int perRow) { return (n + perRow - 1) / perRow; }

    /** Makes a choice of a place; whether the pointer is on it. */
    private boolean hit(int x0, int y0, int cw, int ch, Choice c) {
        Hit hit = new Hit(x0, y0, x0 + cw, y0 + ch, c);
        hits.add(hit);
        return inside(mx, my) && hit.over(mx, my);
    }

    private boolean inside(double px, double py) { return px >= x - 2 && px < x + w + 4 && py >= y && py < y + h; }

    boolean mouseClicked(double px, double py) {
        if (!inside(px, py)) return false;
        for (Hit hit : hits) {
            if (hit.over(px, py)) {
                hit.choice.pick().run();
                return true;
            }
        }
        return false;
    }

    boolean mouseScrolled(double px, double py, double by) {
        if (!inside(px, py)) return false;
        scroll = Math.max(0, scroll - (int) (Math.signum(by) * 20));
        return true;
    }
}
