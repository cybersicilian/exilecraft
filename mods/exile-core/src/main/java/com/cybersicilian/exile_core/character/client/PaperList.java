package com.cybersicilian.exile_core.character.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_SHADE;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * One column of the creation sheet: a ruled list under a heading, written in the Ledger's ink. Rows are picked by
 * click; picked rows are shaded and marked, rows that can't be picked now are faded, headings name a group of rows and
 * a star marks a row recommended now. A list of things with icons has taller rows. Scrolls when it runs long.
 */
final class PaperList {
    static final int ROW = 11, ICON_ROW = 18, HEAD = 14;

    /** A row to pick by its id, or a heading over the rows below it (no id). icon: a 16x16 sprite, or null. */
    record Row(String id, Component label, ResourceLocation icon) {
        Row(String id, Component label) { this(id, label, null); }

        static Row heading(Component label) { return new Row(null, label); }
    }

    private static final String MARK = "★";

    private final Component title;
    private final List<Row> rows;
    private final Predicate<String> picked;
    private final Predicate<String> open;
    private final Consumer<String> click;
    private Predicate<String> marked = id -> false;
    private final int row;
    private int x, y, w, h, scroll;
    /** The row under the mouse at the last render, or null. */
    String hovered;

    PaperList(Component title, List<Row> rows, Predicate<String> picked, Predicate<String> open, Consumer<String> click) {
        this.title = title;
        this.rows = rows;
        this.picked = picked;
        this.open = open;
        this.click = click;
        row = rows.stream().anyMatch(r -> r.icon() != null) ? ICON_ROW : ROW;
    }

    /** Stars the rows {@code marked} answers for now. */
    PaperList marking(Predicate<String> marked) {
        this.marked = marked;
        return this;
    }

    void place(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
    }

    private int visible() { return Math.max(1, (h - HEAD) / row); }

    private int maxScroll() { return Math.max(0, rows.size() - visible()); }

    void render(GuiGraphics g, Font font, int mx, int my) {
        g.drawString(font, title, x, y, INK, false);
        g.fill(x, y + HEAD - 4, x + w, y + HEAD - 3, PAPER_EDGE);
        hovered = null;
        int top = y + HEAD;
        for (int i = 0; i < visible() && i + scroll < rows.size(); i++) {
            Row r = rows.get(i + scroll);
            int ry = top + i * row, ty = ry + (row - 7) / 2;
            if (r.id() == null) {
                g.drawString(font, r.label(), x, ty, FADED, false);
                g.fill(x + font.width(r.label()) + 4, ty + 4, x + w - 4, ty + 5, PAPER_SHADE);
                continue;
            }
            boolean on = picked.test(r.id()), can = on || open.test(r.id());
            boolean over = mx >= x && mx < x + w && my >= ry && my < ry + row;
            if (over) hovered = r.id();
            if (on || over) g.fill(x, ry, x + w, ry + row, PAPER_SHADE);
            if (on) g.fill(x, ry, x + 2, ry + row, GOLD);
            int tx = x + 5;
            if (r.icon() != null) {
                g.blitSprite(r.icon(), tx - 1, ry + 1, 16, 16);
                if (!can) g.fill(tx - 1, ry + 1, tx + 15, ry + 17, 0x88EADCB8);
                tx += 18;
            }
            boolean star = marked.test(r.id());
            String label = font.plainSubstrByWidth(r.label().getString(), x + w - tx - (star ? 13 : 3));
            g.drawString(font, label, tx, ty, can ? INK : FADED, false);
            if (star) g.drawString(font, MARK, x + w - 12, ty, GOLD, false);
        }
        if (maxScroll() > 0) {   // a thin rule shows where in the list the page is
            int barH = Math.max(6, (h - HEAD) * visible() / rows.size());
            int barY = top + (h - HEAD - barH) * scroll / maxScroll();
            g.fill(x + w - 2, barY, x + w, barY + barH, PAPER_EDGE);
        }
    }

    boolean mouseClicked(double mx, double my) {
        if (mx < x || mx >= x + w || my < y + HEAD || my >= y + h) return false;
        int i = (int) ((my - y - HEAD) / row) + scroll;
        if (i < 0 || i >= rows.size()) return false;
        String id = rows.get(i).id();
        if (id == null) return true;
        if (picked.test(id) || open.test(id)) click.accept(id);
        return true;
    }

    boolean mouseScrolled(double mx, double my, double dy) {
        if (mx < x || mx >= x + w || my < y || my >= y + h) return false;
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(dy)));
        return true;
    }
}
