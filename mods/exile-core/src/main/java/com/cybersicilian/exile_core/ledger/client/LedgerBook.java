package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.MAX_COL;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.sprite;

import com.cybersicilian.exile_core.bestiary.client.BestiaryPage;
import com.cybersicilian.exile_core.ledger.client.LedgerScreen.Chapter;
import com.cybersicilian.exile_core.ledger.client.LedgerScreen.Spread;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * The book the Ledger's pages are written in: a stitched leather cover filling the screen, two foxed pages and their
 * spine, a cloth index tab for each chapter down the fore-edge, the open chapter's pages as paper tabs along the top,
 * page numbers, and the red marker that hangs out while a level-up waits. Hovering a chapter's tab fans out its pages,
 * so every page is one click from every other. Sprites: {@code tools/gui/ledger_sprites.py}.
 */
final class LedgerBook {
    private static final int MARGIN = 5, SLIP_H = 13, TAB_OUT = 22, TAB_H = 24, TAB_STEP = 27, COVER = 7, PAD = 17, HALF_GAP = 14,
            ROW = 12, CORNER = 18;
    /** How long a leaf takes to turn. It is only drawn: a click lands on the new page at once. */
    private static final long TURN_MS = 200;
    private static final String[] STAINS = {"ring", "fern", "smudge", "blot"};
    private static final int[][] STAIN_SIZE = {{44, 44}, {22, 19}, {34, 14}, {14, 10}};

    private final LedgerScreen screen;
    private final Font font;
    /** The cover's edges, the pages' edges and the spine, in canvas units. */
    private int x0, y0, x1, y1, px0, py0, px1, py1, mid;
    int lx, rx, top, bottom;
    /** The chapter whose pages are fanned out under the mouse, or null. */
    private Chapter fan;
    private long turnedAt;
    private boolean forward;

    LedgerBook(LedgerScreen screen, Font font) {
        this.screen = screen;
        this.font = font;
    }

    /** Lays the book out on a canvas {@code vw} x {@code vh}; returns the width of a column. */
    int layout(int vw, int vh) {
        int w = Math.min(vw - 2 * MARGIN - TAB_OUT, 2 * (MAX_COL + PAD + HALF_GAP + COVER));
        x0 = (vw - w - TAB_OUT) / 2;
        x1 = x0 + w;
        y0 = MARGIN + SLIP_H;
        y1 = vh - MARGIN - 5;
        px0 = x0 + COVER;
        px1 = x1 - COVER;
        py0 = y0 + COVER - 1;
        py1 = y1 - COVER;
        mid = (px0 + px1) / 2;
        lx = px0 + PAD;
        rx = mid + HALF_GAP;
        top = py0 + 11;
        bottom = py1 - 16;
        return Math.max(100, Math.min(MAX_COL, mid - HALF_GAP - lx));
    }

    int centreX() { return mid; }

    int centreY() { return (py0 + py1) / 2; }

    /** Clips what is drawn next to the pages; the scissor works in GUI units, which the pose's scale {@code k} doesn't reach. */
    void clip(GuiGraphics g, float k) {
        g.enableScissor(Math.round(px0 * k), Math.round(py0 * k), Math.round(px1 * k), Math.round(py1 * k));
    }

    /** A leaf has been turned, towards the back of the book or the front. */
    void turned(boolean towardsBack) {
        turnedAt = Util.getMillis();
        forward = towardsBack;
    }

    // ---- The mouse ---------------------------------------------------------------------------------------------

    /** Follows the mouse: over a tab its chapter fans out, and stays out while the mouse is on the fan. Whether it is on one. */
    boolean hover(int mx, int my) {
        Chapter over = null;
        for (Chapter ch : Chapter.values()) {
            if (screen.shown(ch) && mx >= x1 - 2 && mx < x1 + TAB_OUT && my >= tabY(ch) && my < tabY(ch) + TAB_H) over = ch;
        }
        if (over != null) fan = over;
        else if (fan != null && !inFan(mx, my)) fan = null;
        return fan != null && over == null;
    }

    private boolean inFan(int mx, int my) {
        int[] r = fanAt();
        return mx >= r[0] && mx < x1 && my >= r[1] - 2 && my < r[1] + r[3] + 2;
    }

    /** The fan's x, y, width and height: beside its tab, kept on the page. */
    private int[] fanAt() {
        List<Spread> pages = screen.pages(fan);
        int w = font.width(LedgerScreen.label(fan));
        for (Spread s : pages) w = Math.max(w, font.width(LedgerScreen.label(s)));
        int h = 16 + pages.size() * ROW;
        return new int[] {x1 - 4 - w - 24, Math.max(py0 + 2, Math.min(py1 - h - 4, tabY(fan))), w + 24, h};
    }

    private int tabY(Chapter ch) {
        if (ch == Chapter.SETTINGS) return y1 - 14 - TAB_H;   // the back of the book
        int i = 0;
        for (Chapter c : Chapter.values()) {
            if (c == ch) break;
            if (screen.shown(c)) i++;
        }
        return y0 + 14 + i * TAB_STEP;
    }

    // ---- Drawing -----------------------------------------------------------------------------------------------

    /** Everything under a page's writing, and the tabs. The fan's own hotspots go first, so it takes the click over the page. */
    void draw(GuiGraphics g, Spread open, int number, BestiaryPage.Hot hot) {
        if (fan != null) fanHotspots(hot);
        for (Chapter ch : Chapter.values()) if (screen.shown(ch)) tab(g, ch, open.chapter == ch, hot);
        slips(g, open, hot);
        g.blitSprite(sprite("cover"), x0, y0, x1 - x0, y1 - y0);
        if (open == Spread.BESTIARY) {   // a fold-out plate, creased where its list ends
            g.blitSprite(sprite("plate"), px0, py0, px1 - px0, py1 - py0);
            int crease = lx + BestiaryPage.LIST + 8;
            g.fill(crease, top, crease + 1, bottom, PAPER_EDGE);
        } else {
            g.blitSprite(sprite("page_left"), px0, py0, mid - px0, py1 - py0);
            g.blitSprite(sprite("page_right"), mid, py0, px1 - mid, py1 - py0);
            stains(g, open.ordinal());
        }
        folio(g, number, (px0 + mid) / 2);
        folio(g, number + 1, (mid + px1) / 2);
    }

    private void folio(GuiGraphics g, int n, int x) {
        String s = "– " + n + " –";
        g.drawString(font, s, x - font.width(s) / 2, py1 - 14, FADED, false);
    }

    /** What the pages have picked up: two old marks in the outer corners, different on each spread, under the ink. */
    private void stains(GuiGraphics g, int seed) {
        int a = seed * 7 % 4, b = (seed * 5 + 1) % 4;
        stain(g, a, px0 + 14 + seed * 13 % 40, py1 - 14 - STAIN_SIZE[a][1]);
        if (seed % 3 != 0) stain(g, b, px1 - 16 - STAIN_SIZE[b][0] - seed * 11 % 40, seed % 2 == 0 ? py0 + 8 : py1 - 16 - STAIN_SIZE[b][1]);
    }

    private static void stain(GuiGraphics g, int i, int x, int y) {
        RenderSystem.enableBlend();
        g.blitSprite(sprite("stain/" + STAINS[i]), x, y, STAIN_SIZE[i][0], STAIN_SIZE[i][1]);
    }

    /** A chapter's cloth tab with its icon, tucked under the cover; the open one stands out further. */
    private void tab(GuiGraphics g, Chapter ch, boolean on, BestiaryPage.Hot hot) {
        int y = tabY(ch), out = on ? 3 : fan == ch ? 1 : 0;
        float lit = on ? 1.25f : 1f;
        g.setColor(Math.min(1, (ch.cloth >> 16 & 0xFF) / 220f * lit), Math.min(1, (ch.cloth >> 8 & 0xFF) / 220f * lit), Math.min(1, (ch.cloth & 0xFF) / 220f * lit), 1f);
        g.blitSprite(sprite("tab"), x1 - 8, y, TAB_OUT + 5 + out, TAB_H);
        g.setColor(1f, 1f, 1f, 1f);
        g.blitSprite(sprite("chapter/" + ch.id()), x1 + 1 + out, y + 4, 16, 16);
        if (screen.waiting(ch)) g.fill(x1 + TAB_OUT - 5 + out, y + 2, x1 + TAB_OUT - 1 + out, y + 6, 0xFFFFD27A);
        hot.add(x1 - 2, y, TAB_OUT + 2, TAB_H, () -> screen.open(ch), null);
    }

    /** The open chapter's pages as paper tabs along the top, the open page's the same paper as the page. */
    private void slips(GuiGraphics g, Spread open, BestiaryPage.Hot hot) {
        int x = lx - 4;
        for (Spread s : screen.pages(open.chapter)) {
            boolean on = s == open;
            Component name = LedgerScreen.label(s);
            int w = font.width(name) + 14, y = y0 - SLIP_H + (on ? 0 : 1);
            g.blitSprite(sprite(on ? "slip_on" : "slip"), x, y, w, SLIP_H + 6);
            g.drawString(font, name, x + 7, y0 - SLIP_H + 3, on ? INK : 0xFF6A5438, false);
            if (screen.waiting(s)) g.fill(x + w - 6, y + 3, x + w - 3, y + 6, 0xFFB0302A);
            hot.add(x, y, w, SLIP_H - 1, () -> screen.turnTo(s, null), screen.tip(s));
            x += w + 2;
        }
    }

    /** Over the writing: the marker while a level-up waits, the corners to turn, the turning leaf and the fan. */
    void drawOver(GuiGraphics g, boolean drafts, int mx, int my, BestiaryPage.Hot hot, Runnable toDraft, Runnable back, Runnable on) {
        if (drafts) {
            int bx = mid - 4;
            g.blitSprite(sprite("ribbon"), bx, y1 - 17, 9, 26);
            hot.add(bx, y1 - 17, 9, 24, toDraft, List.of(Component.translatable("exile_core.ledger.to_draft")));
        }
        corner(g, px0 + 5, true, mx, my, hot, back);
        corner(g, px1 - 5, false, mx, my, hot, on);
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);   // over the items a page draws
        leaf(g);
        if (fan != null) drawFan(g, mx, my);
        g.pose().popPose();
    }

    /** A page's lower outer corner: under the mouse it curls, and a click turns the page. */
    private void corner(GuiGraphics g, int x, boolean left, int mx, int my, BestiaryPage.Hot hot, Runnable turn) {
        int hx = left ? x : x - CORNER, hy = py1 - 5 - CORNER;
        boolean hover = mx >= hx && mx < hx + CORNER && my >= hy && my < hy + CORNER;
        int size = hover ? 13 : 5;
        for (int i = 0; i < size; i++) {
            int y = py1 - 5 - i, w = size - i;
            g.fill(left ? x : x - w, y - 1, left ? x + w : x, y, i == 0 || w == 1 ? 0xFFAC966E : 0xFFD9C79E);
        }
        hot.add(hx, hy, CORNER, CORNER, turn, null);
    }

    /** The leaf in the air: it folds in to the spine on one side and opens out on the other. */
    private void leaf(GuiGraphics g) {
        float p = (Util.getMillis() - turnedAt) / (float) TURN_MS;
        if (p < 0 || p >= 1) return;
        boolean lifting = p < 0.5f;
        int w = Math.round((lifting ? 1 - 2 * p : 2 * p - 1) * (px1 - mid));
        if (w < 2) return;
        boolean right = lifting == forward;
        g.blitSprite(sprite(right ? "page_right" : "page_left"), right ? mid : mid - w, py0, w, py1 - py0);
        int shade = Math.round(0x50 * (lifting ? 2 * p : 2 - 2 * p)) << 24;
        g.fill(right ? mid : mid - w, py0, right ? mid + w : mid, py1, shade);
    }

    private void fanHotspots(BestiaryPage.Hot hot) {
        int[] r = fanAt();
        int y = r[1] + 14;
        for (Spread s : screen.pages(fan)) {
            hot.add(r[0] + 3, y, r[2] - 6, ROW, () -> screen.turnTo(s, null), screen.tip(s));
            y += ROW;
        }
        hot.add(r[0], r[1], r[2], r[3], null, null);   // nothing under the fan is clicked through it
    }

    /** A chapter's pages on a slip beside its tab. */
    private void drawFan(GuiGraphics g, int mx, int my) {
        int[] r = fanAt();
        g.blitSprite(sprite("note"), r[0], r[1], r[2] + 2, r[3] + 2);
        g.drawString(font, LedgerScreen.label(fan), r[0] + 6, r[1] + 4, 0xFF8A2A1A, false);
        int y = r[1] + 14;
        for (Spread s : screen.pages(fan)) {
            if (mx >= r[0] + 3 && mx < r[0] + r[2] - 3 && my >= y && my < y + ROW) g.fill(r[0] + 3, y, r[0] + r[2] - 3, y + ROW, 0x33A8781A);
            g.drawString(font, LedgerScreen.label(s), r[0] + 10, y + 2, INK, false);
            if (screen.waiting(s)) g.fill(r[0] + r[2] - 9, y + 4, r[0] + r[2] - 6, y + 7, 0xFFB0302A);
            y += ROW;
        }
    }
}
