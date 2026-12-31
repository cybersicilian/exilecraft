package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.TownInk.*;

import com.cybersicilian.exile_core.ui.client.dusk.CivicGlyph;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Status and order always have separate columns, even when Settle turns into Confirm. */
record CampTable(int width) {
    int status() { return 106 + (width - 298) / 4; }
    int action() { return width - 62 - (width - 298) / 10; }

    void head(GuiGraphics g, Font f, int x, int y, int h, int first, int count, int total, boolean pending) {
        g.fill(x, y, x + width, y + h - 1, HEAD);
        var range = CampTab.text("range", Math.min(first + 1, total), Math.min(first + count, total), total);
        CivicGlyph.CAMP.draw(g, x + 4, y + 3);
        label(g, f, range.getString(), x + 19, y + 4, status() - 21, GOLD);
        label(g, f, CampTab.text("status").getString(), x + status() + 8, y + 4, action() - status() - 10, PALE);
        if (pending) CivicGlyph.CLOCK.draw(g, x + (width + action()) / 2 - 5, y + 3);
        else g.drawCenteredString(f, CampTab.text("order"), x + (width + action()) / 2, y + 4, GOLD);
    }

    void line(GuiGraphics g, Font f, int x, int top, int h, int index, CampRows type, CampTab.Row row,
              boolean hover, boolean selected, boolean primary, boolean reviewing, boolean pending) {
        int middle = top + h / 2, y = middle - 4;
        row(g, x, top, width, h - 1, index, hover, selected);
        switch (type) {
            case ARRIVALS -> {
                if (primary) CivicGlyph.WORKERS.draw(g, x + 5, middle - 6);
                else icon(g, row.icon(), x + 10, middle);
            }
            case CROFT -> FieldGlyph.HOME.center(g, x + 10, middle);
            case YARD -> FieldGlyph.PILE.center(g, x + 10, middle);
            case WOODLOT -> FieldGlyph.PINE.center(g, x + 10, middle);
            case PIT -> FieldGlyph.PICK.center(g, x + 10, middle);
            case FIELD -> FieldGlyph.SHEAF.center(g, x + 10, middle);
            case SHOP -> FieldGlyph.BENCH.center(g, x + 10, middle);
            case LODGE -> CivicGlyph.BEDS.draw(g, x + 5, middle - 6);
            case GROWTH -> CivicGlyph.ZONES.draw(g, x + 5, middle - 6);
            case WORKS -> CivicGlyph.WORKS.draw(g, x + 5, middle - 6);
            case BUILDERS -> CivicGlyph.JOBS.draw(g, x + 5, middle - 6);
            case CREW -> CivicGlyph.WORKERS.draw(g, x + 5, middle - 6);
            case WATCH -> CivicGlyph.WATCH.draw(g, x + 5, middle - 6);
            default -> icon(g, row.icon(), x + 10, middle);
        }
        label(g, f, row.title().getString(), x + 19, y, status() - 22, INK);
        if (row.warn()) g.drawString(f, "!", x + status(), y, WARN, false);
        label(g, f, row.state().getString(), x + status() + 8, y, action() - status() - 11, row.warn() ? WARN : PALE);
        int left = x + action(), span = width - action();
        g.fill(left, top + 1, x + width, top + h - 2, reviewing ? 0xFF744528 : primary || hover ? SELECT : HEAD);
        if (primary || reviewing) g.renderOutline(left, top + 1, span, h - 3, GOLD);
        String action = row.action().getString();
        int inset = Math.max(3, (span - f.width(action)) / 2);
        label(g, f, action, left + inset, y, span - inset - 3, pending ? DIM : GOLD);
    }
}
