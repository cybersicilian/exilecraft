package com.cybersicilian.exile_core.character.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_SHADE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile_core.character.CharacterNet.Line;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * The Traits page's choices (docs/characters.md, The creation sheet): the current draw of boons and flaws in one table, a
 * row per trait group (Body, Senses...) with the group's boons left of the rule and its flaws right of it, under the
 * trait points. Click an icon to take or drop it; its name and what it does are written under the figure on hover. A full column fades its untaken choices.
 */
final class TraitTable {
    private static final int CELL = Icon.SIZE + 2, PURSE = 14, HEAD = 14, RULE = 5, GEM = 8;

    /** A trait's place in the table: its x on screen, its y from the table's top before scrolling. */
    private record Cell(boolean boon, String id, int x, int y) {}

    /** A trait group's name, and its row's top (from the table's top) and height. */
    private record Group(Component name, int y, int h) {}

    private final Draft draft;
    private List<Line> laidOutBoons, laidOutFlaws;
    private final List<Cell> cells = new ArrayList<>();
    private final List<Group> groups = new ArrayList<>();
    private int x, y, w, h, scroll, total, boonX, flawX;
    /** The trait under the mouse at the last render, as "boon:id" or "flaw:id", or null. */
    String hovered;

    TraitTable(Draft draft) { this.draft = draft; }

    void place(Font font, int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        layout(font);
    }

    private int top() { return y + PURSE + HEAD; }

    private int height() { return h - PURSE - HEAD; }

    /** Lays the groups out in the order the view lists their traits, each as many icon rows as its longer side needs. */
    private void layout(Font font) {
        laidOutBoons = draft.offeredBoons;
        laidOutFlaws = draft.offeredFlaws;
        cells.clear();
        groups.clear();
        List<String> order = new ArrayList<>();
        for (List<Line> side : List.of(draft.offeredBoons, draft.offeredFlaws)) {
            for (Line l : side) if (!order.contains(l.group())) order.add(l.group());
        }
        int labelW = 0;
        for (String id : order) labelW = Math.max(labelW, font.width(groupName(id)));
        labelW += 6;
        int cols = Math.max(2, (w - labelW - RULE - 3) / CELL), boonCols = (cols + 1) / 2, flawCols = cols - boonCols;
        boonX = x + labelW;
        flawX = boonX + boonCols * CELL + RULE;
        int ry = 0;
        for (String id : order) {
            int rows = Math.max(1, Math.max(lay(true, id, boonX, boonCols, ry), lay(false, id, flawX, flawCols, ry)));
            groups.add(new Group(groupName(id), ry, rows * CELL));
            ry += rows * CELL + 3;
        }
        total = ry;
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
    }

    /** Places one side of a group in rows of {@code cols} from {@code ry}, and says how many rows it took. */
    private int lay(boolean boon, String group, int at, int cols, int ry) {
        int i = 0;
        for (Line l : boon ? draft.offeredBoons : draft.offeredFlaws) {
            if (!l.group().equals(group)) continue;
            cells.add(new Cell(boon, l.id(), at + i % cols * CELL, ry + i / cols * CELL));
            i++;
        }
        return (i + cols - 1) / cols;
    }

    private int maxScroll() { return Math.max(0, total - height()); }

    static Component groupName(String id) {
        return Component.translatable("exile_core.creation.trait_group." + (id.isEmpty() ? "other" : id));
    }

    void render(GuiGraphics g, Font font, int mx, int my) {
        if (laidOutBoons != draft.offeredBoons || laidOutFlaws != draft.offeredFlaws) layout(font);
        g.drawString(font, Component.translatable("exile_core.creation.trait_points"), x, y + 2, INK, false);
        purse(g, font, draft, x + w - purseWidth(font, draft), y + 2);
        int hy = y + PURSE;
        head(g, font, "boons", draft.boons.size(), draft.view.maxBoons(), boonX, hy);
        head(g, font, "flaws", draft.flaws.size(), draft.view.maxFlaws(), flawX, hy);
        g.fill(x, hy + HEAD - 4, x + w, hy + HEAD - 3, PAPER_EDGE);

        int top = top(), bottom = top + height();
        g.enableScissor(x, top, x + w, bottom);
        g.fill(flawX - 3, top, flawX - 2, bottom, PAPER_SHADE);
        for (int i = 0; i < groups.size(); i++) {
            Group gr = groups.get(i);
            int gy = top + gr.y() - scroll;
            if (i > 0) g.fill(x, gy - 2, x + w, gy - 1, PAPER_SHADE);
            g.drawString(font, gr.name(), x, gy + (CELL - 8) / 2, FADED, false);
        }
        hovered = null;
        boolean inside = mx >= x && mx < x + w && my >= top && my < bottom;
        for (Cell c : cells) {
            int cy = top + c.y() - scroll;
            if (cy + CELL <= top || cy >= bottom) continue;
            boolean on = (c.boon() ? draft.boons : draft.flaws).contains(c.id());
            String why = draft.closed(c.boon(), c.id());
            boolean over = inside && mx >= c.x() && mx < c.x() + CELL && my >= cy && my < cy + CELL;
            if (over) hovered = (c.boon() ? "boon:" : "flaw:") + c.id();
            if (on || over) g.fill(c.x(), cy, c.x() + CELL, cy + CELL, PAPER_SHADE);
            if (on) frame(g, c.x(), cy, c.boon() ? GOLD : RED_INK);
            Icon icon = c.boon() ? Icon.boon(c.id()) : Icon.flaw(c.id());
            icon.draw(g, c.x() + 1, cy + 1);
            if (draft.view.traits().value(c.id()) == 2) {
                // A pair of pips on the lower edge marks two points without adding a slot.
                int right = c.x() + CELL - 1, bottomEdge = cy + CELL - 1;
                g.fill(right - 7, bottomEdge - 4, right, bottomEdge, PAPER);
                g.fill(right - 6, bottomEdge - 3, right - 4, bottomEdge - 1, INK);
                g.fill(right - 3, bottomEdge - 3, right - 1, bottomEdge - 1, INK);
            }
            if (why != null) g.fill(c.x() + 1, cy + 1, c.x() + CELL - 1, cy + CELL - 1, 0x99EADCB8);
            if ("conflict".equals(why)) {
                // Distinguish incompatible choices from full slots, clear of the price pips.
                int left = c.x() + 1;
                g.fill(left, cy + 1, left + 7, cy + 8, PAPER);
                for (int i = 0; i < 5; i++) {
                    g.fill(left + 1 + i, cy + 2 + i, left + 2 + i, cy + 3 + i, INK);
                    g.fill(left + 5 - i, cy + 2 + i, left + 6 - i, cy + 3 + i, INK);
                }
            }
        }
        g.disableScissor();
        if (maxScroll() > 0) {   // a thin rule shows where in the table the page is
            int barH = Math.max(6, height() * height() / Math.max(1, total));
            int barY = top + (height() - barH) * scroll / maxScroll();
            g.fill(x + w - 2, barY, x + w, barY + barH, PAPER_EDGE);
        }
    }

    /** A column's heading: its name and how many of its slots are taken. */
    private static void head(GuiGraphics g, Font font, String key, int taken, int max, int at, int hy) {
        Component name = Component.translatable("exile_core.creation." + key);
        g.drawString(font, name, at, hy, INK, false);
        g.drawString(font, taken + "/" + max, at + font.width(name) + 4, hy, taken >= max ? GOLD : FADED, false);
    }

    private static void frame(GuiGraphics g, int x, int y, int colour) {
        g.fill(x, y, x + CELL, y + 1, colour);
        g.fill(x, y + CELL - 1, x + CELL, y + CELL, colour);
        g.fill(x, y, x + 1, y + CELL, colour);
        g.fill(x + CELL - 1, y, x + CELL, y + CELL, colour);
    }

    boolean mouseClicked(double mx, double my) {
        int top = top();
        if (mx < x || mx >= x + w || my < top || my >= top + height()) return false;
        for (Cell c : cells) {
            int cy = top + c.y() - scroll;
            if (mx >= c.x() && mx < c.x() + CELL && my >= cy && my < cy + CELL) draft.toggle(c.boon(), c.id());
        }
        return true;
    }

    boolean mouseScrolled(double mx, double my, double dy) {
        if (mx < x || mx >= x + w || my < y || my >= y + h) return false;
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(dy) * CELL));
        return true;
    }

    // ---- the trait points as gems ---------------------------------------------------------------------------------

    /** How wide {@link #purse} draws. */
    static int purseWidth(Font font, Draft d) { return gems(d) * GEM + 2 + font.width(purseText(d)); }

    /** The count remains readable when symbols or colours are hard to distinguish. */
    static void purse(GuiGraphics g, Font font, Draft d, int x, int y) {
        int budget = d.budget(), spent = d.spent(), n = gems(d);
        for (int i = 0; i < n; i++) gem(g, x + i * GEM, y, i < spent, i >= budget);
        g.drawString(font, purseText(d), x + n * GEM + 2, y, d.pointsLeft() < 0 ? RED_INK : INK, false);
    }

    private static int gems(Draft d) { return Math.max(d.budget(), d.spent()); }

    private static Component purseText(Draft d) {
        int left = d.pointsLeft();
        return Component.translatable(left < 0 ? "exile_core.creation.points_over" : "exile_core.creation.points_left", Math.abs(left));
    }

    private static void gem(GuiGraphics g, int x, int y, boolean spent, boolean over) {
        int ink = over ? RED_INK : spent ? PAPER_EDGE : GOLD;
        for (int row = 0; row < 7; row++) {
            int inset = Math.abs(3 - row);
            g.fill(x + inset, y + row, x + 7 - inset, y + row + 1, ink);
            if (spent && inset < 3) g.fill(x + inset + 1, y + row, x + 6 - inset, y + row + 1, PAPER);
        }
        if (over) {
            for (int i = 1; i < 6; i++) {
                g.fill(x + i, y + i, x + i + 1, y + i + 1, RED_INK);
                g.fill(x + 6 - i, y + i, x + 7 - i, y + i + 1, RED_INK);
            }
        } else if (!spent) g.fill(x + 2, y + 2, x + 4, y + 3, PAPER);
    }
}
