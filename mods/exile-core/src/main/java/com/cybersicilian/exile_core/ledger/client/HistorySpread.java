package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile.rules.annals.Timeline;
import com.cybersicilian.exile_core.ledger.HistoryPage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * The Ledger's History spread (docs/history-skill.md): one timeline across both pages, what happened here above the line
 * and everywhere below it, filling in as events are learned (inked), glimpsed (shaded) and, for a historian who sees the
 * gaps, yet to find (bare). Under it the events themselves, newest first: here on the left, everywhere else on the right.
 * Choosing a stretch of years shows only those; choosing it again shows all. Reads {@link HistoryPage#latest}.
 */
final class HistorySpread {
    static final int BAND = 22, AXIS = 11, LEAST_BIN = 5;

    /** The chosen stretch's first year, or null for every year; and how far each list is scrolled. */
    private Long chosen;
    private final int[] offset = new int[2];

    void draw(LedgerCtx c) {
        HistoryPage page = HistoryPage.latest;
        int x0 = c.lx(), x1 = c.rx() + w(), most = Math.max(1, (x1 - x0) / LEAST_BIN);
        Timeline here = Timeline.cut(page.here(), page.first(), page.now(), most);
        Timeline world = Timeline.cut(page.world(), page.first(), page.now(), most);
        Timeline.Bin open = chosen == null ? null : world.bins().stream().filter(b -> b.holds(chosen)).findFirst().orElse(null);
        c.text(tr("history.here", known(page.here())), x0, c.top(), INK);
        c.right(tr("history.world", known(page.world())).getString(), x1, c.top(), INK);

        int up = c.top() + 12, axis = up + BAND, down = axis + AXIS;
        int n = world.bins().size();
        float step = (x1 - x0) / (float) n;
        for (int i = 0; i < n; i++) {
            int bx = x0 + Math.round(i * step), bw = Math.max(1, x0 + Math.round((i + 1) * step) - bx - 1);
            Timeline.Bin h = here.bins().get(i), o = world.bins().get(i);
            if (open == o) c.g().fill(bx - 1, up, bx + bw + 1, down + BAND, PAPER_SHADE);
            stack(c, bx, bw, axis, -1, h, here.tallest());
            stack(c, bx, bw, down, 1, o, world.tallest());
            long year = o.from();
            c.hot().add(bx, up, Math.max(2, bw + 1), down + BAND - up, () -> choose(open == o ? null : year), tip(h, o));
        }
        c.g().fill(x0, axis, x1, axis + 1, PAPER_EDGE);
        c.g().fill(x0, down - 1, x1, down, PAPER_EDGE);
        c.text(Component.literal(year(page.first())), x0, axis + 2, FADED);
        c.right(year(page.now()), x1, axis + 2, FADED);
        Component mid = open == null ? tr("history.all") : span(open);
        c.text(mid, (x0 + x1 - c.font().width(mid)) / 2, axis + 2, open == null ? FADED : INK);

        int top = down + BAND + 8;
        list(c, page, open, true, c.lx(), top);
        list(c, page, open, false, c.rx(), top);
    }

    private void choose(Long year) {
        chosen = year;
        offset[0] = offset[1] = 0;
    }

    private static int known(List<Timeline.Year> years) { return years.stream().mapToInt(Timeline.Year::known).sum(); }

    /** A stretch's column, growing away from the line: what is known, then glimpsed, then the blanks. */
    private static void stack(LedgerCtx c, int x, int w, int base, int dir, Timeline.Bin b, int tallest) {
        if (tallest == 0) return;
        int at = 0;
        int[] counts = {b.known(), b.glimpsed(), b.blank()}, colours = {INK, RESONANT, PAPER_EDGE};
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] == 0) continue;
            int h = Math.max(2, Math.round(counts[i] * (BAND - 4) / (float) tallest));
            h = Math.min(h, BAND - 1 - at);
            if (h <= 0) return;
            int y0 = dir < 0 ? base - at - h : base + at, y1 = y0 + h;
            c.g().fill(x, y0, x + w, y1, colours[i]);
            if (i == 2 && h > 2 && w > 2) c.g().fill(x + 1, y0 + 1, x + w - 1, y1 - 1, PAPER);
            at += h;
        }
    }

    private static List<Component> tip(Timeline.Bin here, Timeline.Bin world) {
        List<Component> tip = new ArrayList<>();
        tip.add(span(world));
        tip.add(tr("history.here", here.known()));
        tip.add(tr("history.bin", world.known(), world.glimpsed()));
        if (world.blank() > 0) tip.add(tr("history.blank", world.blank()));
        return tip;
    }

    private static Component span(Timeline.Bin b) {
        return b.from() == b.to() ? tr("history.year", year(b.from())) : tr("history.years", year(b.from()), year(b.to()));
    }

    /** A year of the Fall; those before it are counted back from it. */
    private static String year(long year) { return year > 0 ? Long.toString(year) : tr("history.before", 1 - year).getString(); }

    /** The events of the chosen years, newest first, from this list's scroll on; arrows at the foot scroll it. */
    private void list(LedgerCtx c, HistoryPage page, Timeline.Bin open, boolean here, int x, int top) {
        List<HistoryPage.Row> rows = page.rows().stream().filter(r -> r.here() == here && (open == null || open.holds(r.year()))).toList();
        if (rows.isEmpty()) {
            c.wrap(tr(here && open == null ? "history.none_here" : "history.none"), x, top, FADED);
            return;
        }
        int which = here ? 0 : 1, y = top, i = offset[which] = Math.min(offset[which], rows.size() - 1);
        int foot = c.bottom() - 11;
        for (; i < rows.size(); i++) {
            HistoryPage.Row r = rows.get(i);
            List<FormattedCharSequence> lines = c.font().split(text(r), w() - 2);
            if (y + lines.size() * 9 > foot && y > top) break;
            for (FormattedCharSequence line : lines) {
                if (y + 9 > foot) break;
                c.g().drawString(c.font(), line, x, y, r.known() ? INK : RESONANT, false);
                y += 9;
            }
            y += 4;
        }
        if (offset[which] > 0) {
            c.text(Component.literal("▲"), x, foot + 2, FADED);
            c.hot().add(x, foot + 1, 20, 10, () -> offset[which] = Math.max(0, offset[which] - 4), null);
        }
        if (i < rows.size()) {
            int next = i;
            Component more = Component.literal("▼ ").append(tr("history.more", rows.size() - i));
            c.text(more, x + 24, foot + 2, FADED);
            c.hot().add(x + 24, foot + 1, c.font().width(more), 10, () -> offset[which] = next, null);
        }
    }

    /** A known event's own line; a glimpsed one's year and sort, and which way it lies for a historian on its trail. */
    private static Component text(HistoryPage.Row r) {
        if (r.known()) return Component.literal(r.line());
        var out = Component.empty().append(tr("history.year", year(r.year()))).append(": ")
                .append(tr("history.sort." + r.sort().name().toLowerCase(Locale.ROOT)));
        var player = Minecraft.getInstance().player;
        if (r.trail() && player != null) out.append(", ").append(LogPages.way(r.x() - player.getX(), r.z() - player.getZ()));
        return out;
    }
}
