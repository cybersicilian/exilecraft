package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.client.TownPlan.Choice;
import com.cybersicilian.exile_core.ui.client.dusk.CivicGlyph;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

import static com.cybersicilian.exile_command.client.TownInk.*;
import static com.cybersicilian.exile_command.client.TownPlan.*;

/** One line for town facts, one for tools. The terrain between them stays available for orders. */
final class TownPlanPanel {
    private TownPlanPanel() {}

    record View(Signature sign, int people, int beds, long logs, long stone, Choice brush, Choice next,
                Component cue, List<Choice> marked, List<Choice> paused, boolean yardWorking) {
        View {
            marked = List.copyOf(marked);
            paused = List.copyOf(paused);
        }
        String end() {
            if (!sign.empty()) return "goods";
            if (sign.pending()) return "waiting";
            return sign.review() ? "confirm" : "settle";
        }
        String value(Choice c) {
            return switch (c) {
                case CREW -> people < 0 ? "?" : Integer.toString(people);
                case BEDS -> beds < 0 ? "?" : Integer.toString(beds);
                case LOGS -> Long.toString(logs);
                case STONE -> Long.toString(stone);
                default -> "";
            };
        }
    }

    static Component text(String name, Object... words) { return word("ground." + name, words); }

    /** Show the same person and current activity as Camp without obscuring their work in the world. */
    static void resident(GuiGraphics g, Font f, TownPlanLayout box, CampTab.Row r) {
        int x = box.x() + 2, end = x + box.span() - 4, y = box.hint();
        g.fill(x, y, end, y + 14, BG);
        CivicGlyph.WORKERS.draw(g, x + 3, y + 2);
        String link = text("crew").getString();
        int action = end - 17 - Math.min(f.width(link), 66);
        int split = Math.min(x + Math.max(60, f.width(r.title()) + 24), x + (action - x) / 2);
        label(g, f, r.title().getString(), x + 18, y + 3, split - x - 21, GOLD);
        label(g, f, r.state().getString(), split + 2, y + 3, action - split - 5, INK);
        label(g, f, link, action, y + 3, end - action - 16, PALE);
        g.drawString(f, "›", end - 10, y + 3, GOLD, false);
    }

    /** A cursor on the land can replace the hint with today's output without opening a table. */
    static void district(GuiGraphics g, Font f, TownPlanLayout box, DistrictTray.Shown plot) {
        var view = plot.view();
        var stats = view.status();
        int x = box.x() + 2, end = x + box.span() - 4, y = box.hint();
        g.fill(x, y, end, y + 14, BG);
        FieldGlyph.of(plot.kind()).center(g, x + 8, y + 7);
        ZoneLayer.seal(g, plot.mark(), x + 21, y + 7);
        boolean paused = view.priority() == 0;
        String state = paused ? word("paused").getString()
                : !stats.lacks().isEmpty() ? DistrictTable.lacks(stats)
                : word("zone_output", stats.workers(), stats.yield()).getString();
        int split = Math.max(x + 97, end - f.width(state) - 23);
        label(g, f, view.name(), x + 30, y + 3, split - x - 34, GOLD);
        label(g, f, state, split, y + 3, end - split - 17, paused || !stats.lacks().isEmpty() ? WARN : INK);
        g.drawString(f, "›", end - 10, y + 3, GOLD, false);
    }

    static void draw(GuiGraphics g, Font f, TownPlanLayout box, View v, Choice hover, boolean hint) {
        int x = box.x(), y = TownPlanLayout.NORTH;
        g.fill(x, y, x + box.span(), y + TownPlanLayout.TH, BG);
        g.renderOutline(x, y, box.span(), TownPlanLayout.TH, SEAM);
        for (int i = 0; i < TOP.size(); i++) {
            var c = TOP.get(i);
            int l = box.top(i), w = box.top(i + 1) - l, cy = y + 9;
            if (c == hover) g.fill(l, y + 1, l + w, y + 17, SELECT);
            if (i != 0) g.fill(l, y + 4, l + 1, y + 14, RULE);
            String s = v.value(c);
            if (s.isEmpty()) s = text(c.key).getString();
            if (f.width(s) > w - 18 && v.value(c).isEmpty()) s = "";
            int at = l + Math.max(1, (w - 12 - (s.isEmpty() ? 0 : f.width(s) + 3)) / 2);
            if (c == Choice.LOGS || c == Choice.STONE)
                TownInk.icon(g, c == Choice.LOGS ? Items.OAK_LOG : Items.COBBLESTONE, at + 6, cy);
            else c.icon(g, at + 6, cy);
            if (!s.isEmpty()) label(g, f, s, at + 15, cy - 4, l + w - at - 16, c == hover ? GOLD : INK);
        }

        y = box.bottom();
        g.fill(x, y, x + box.span(), y + TownPlanLayout.BH, BG);
        g.renderOutline(x, y, box.span(), TownPlanLayout.BH, SEAM);
        for (int i = 0; i < BOTTOM.size(); i++) {
            var c = BOTTOM.get(i);
            int l = box.col(i), w = box.col(i + 1) - l, cx = l + w / 2;
            boolean current = c == v.brush || c == Choice.SIGN && v.sign.review();
            boolean more = c == Choice.PAINT || c == Choice.BUILD;
            int color = current ? SELECT : c == hover ? HEAD : more ? BG : BED;
            g.fill(l, y + 2, l + w - 1, y + 31, color);
            if (current || c == hover) g.renderOutline(l, y + 2, w - 1, 29, current ? GOLD : INK);
            if (current) g.fill(l + 2, y + 28, l + w - 3, y + 30, GOLD);
            if (more) {
                c.icon(g, cx - 1, y + 10);
                g.drawString(f, c == Choice.BUILD ? "N" : "K", cx - 3, y + 19, DIM, false);
                continue;
            }
            if (c == Choice.SIGN && !v.sign.empty()) CivicGlyph.GOODS.draw(g, cx - 6, y + 5);
            else c.icon(g, cx - 1, y + 10);
            String name = text(c == Choice.SIGN ? v.end() : c.key).getString();
            if (f.width(name) > w - 3 && BRUSHES.contains(c)) name = text("short." + c.key).getString();
            int start = l + Math.max(1, (w - f.width(name)) / 2);
            boolean lead = c == Choice.SIGN && v.sign.empty() && !v.sign.pending() && v.sign.space();
            label(g, f, name, start, y + 18, l + w - start - 1, lead || current ? GOLD : INK);
            if (v.paused.contains(c)) pause(g, l + w - 8, y + 6);
            else if (c == Choice.YARD && v.yardWorking) check(g, l + w - 9, y + 6);
            else if (v.marked.contains(c)) g.renderOutline(l + w - 8, y + 5, 5, 5, PALE);
            if (!current && c == v.next) {
                g.fill(cx - 3, y - 2, cx + 2, y - 1, GOLD);
                g.fill(cx - 2, y - 1, cx + 1, y, GOLD);
                g.fill(cx - 1, y, cx, y + 1, GOLD);
            }
        }
        if (hint) {
            int left = x + 2, end = left + box.span() - 4;
            g.fill(left, box.hint(), end, box.hint() + 14, BG);
            if (v.next != null) v.next.icon(g, left + 8, box.hint() + 7);
            int at = left + (v.next == null ? 5 : 18);
            label(g, f, v.cue.getString(), at, box.hint() + 3, end - at - 4, v.sign.review() ? GOLD : INK);
        }
    }

    private static void pause(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 2, y + 5, WARN);
        g.fill(x + 3, y, x + 5, y + 5, WARN);
    }

    private static void check(GuiGraphics g, int x, int y) {
        for (int i = 0; i < 3; i++) g.fill(x + i, y + 2 + i, x + i + 1, y + 4 + i, GREEN);
        for (int i = 0; i < 5; i++) g.fill(x + 2 + i, y + 4 - i, x + 3 + i, y + 6 - i, GREEN);
    }
}
