package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.sprite;

import com.cybersicilian.exile.rules.calendar.CalendarDate;
import com.cybersicilian.exile.rules.calendar.Reckoning;
import com.cybersicilian.exile_core.calendar.CalendarSync;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.ledger.LedgerPlaces;
import com.cybersicilian.exile_core.ledger.LedgerView;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;

/**
 * The Diary: the notes written down for this character (hints, word from elsewhere) and the places found, by day in the
 * Reckoning ({@code docs/calendar.md}), newest first, on ruled paper with a mark in the margin. Each day is headed by its
 * date, underlined in red ("Today" and "Yesterday" said so); the places found on one day are one line ("Found Greywater
 * (lake), Thornfell (fells)."), which opens the Places page. Notes written before they were dated stand under "Earlier".
 */
final class DiaryPage {
    private static final int LINE = 10, MARGIN = 13, HEAD = 22;

    /** Something written on a day. */
    private record Entry(long day, String mark, Component text, List<Component> tip) {}

    /** One ruled line: part of an entry, a day's heading (with its year on the right), or blank (no text). */
    private record Row(FormattedCharSequence text, String mark, String year, List<Component> tip) {
        static final Row BLANK = new Row(null, null, null, null);

        boolean heading() { return year != null; }
    }

    private LedgerView seen;
    private int seenRows, seenW, leaf;
    private List<List<Row>> columns = List.of();

    void draw(LedgerCtx c, Runnable toPlaces) {
        LedgerClient.notesRead();
        LedgerClient.placesRead();
        int y0 = c.top() + HEAD, rows = (c.bottom() - 11 - y0) / LINE;
        if (seen != c.view() || seenRows != rows || seenW != w()) {
            seen = c.view();
            seenRows = rows;
            seenW = w();
            columns = columns(rows(c.font(), entries(c.view())), rows);
            leaf = Math.min(leaf, Math.max(0, (columns.size() - 1) / 2));
        }
        c.header(tr("diary"), c.lx());
        OptionalLong today = CalendarSync.clientToday();
        if (today.isPresent()) {
            Component date = Component.empty().append(date(today.getAsLong())).append(", " + year(today.getAsLong()));
            c.right(date.getString(), c.rx() + w(), c.top() + 3, FADED);
        }
        if (columns.isEmpty()) c.wrap(tr("no_notes"), c.lx() + MARGIN, y0 + 1, FADED);
        column(c, c.lx(), y0, rows, 2 * leaf, toPlaces);
        column(c, c.rx(), y0, rows, 2 * leaf + 1, toPlaces);
        int foot = c.bottom() - 9, last = (columns.size() - 1) / 2;
        if (leaf > 0) link(c, tr("diary.newer"), c.lx(), foot, () -> leaf--);
        if (leaf < last) link(c, tr("diary.older"), c.rx() + w() - c.font().width(tr("diary.older")), foot, () -> leaf++);
    }

    private static void link(LedgerCtx c, Component text, int x, int y, Runnable click) {
        c.text(text, x, y, RED_INK);
        c.hot().add(x, y - 1, c.font().width(text), 10, click, null);
    }

    private void column(LedgerCtx c, int x, int y0, int rows, int at, Runnable toPlaces) {
        LedgerInk.ruled(c.g(), x, y0, w(), rows, LINE, MARGIN);
        if (at >= columns.size()) return;
        int y = y0;
        for (Row r : columns.get(at)) {
            if (r.text() != null) {
                if (r.heading()) {
                    LedgerInk.dated(c.g(), c.font(), r.text(), x + MARGIN, y, LINE);
                    c.right(r.year(), x + w(), y + 1, FADED);
                } else c.g().drawString(c.font(), r.text(), x + MARGIN, y + 1, INK, false);
                if (r.mark() != null) c.g().blitSprite(sprite("mark/" + r.mark()), x + 1, y + 2, 7, 6);
                if (r.tip() != null) c.hot().add(x + MARGIN, y, w() - MARGIN, LINE, toPlaces, r.tip());
            }
            y += LINE;
        }
    }

    // ---- What is written ---------------------------------------------------------------------------------------

    /** The notes, and one entry a day for the places found that day; newest first, a day's places after its notes. */
    private static List<Entry> entries(LedgerView v) {
        List<Entry> out = new ArrayList<>();
        for (LedgerNotes.Note n : v.notes()) out.add(new Entry(n.day(), "note", Component.translatable(n.key()), null));
        Map<Long, List<LedgerPlaces.Place>> byDay = new LinkedHashMap<>();
        for (LedgerPlaces.Place p : v.places()) byDay.computeIfAbsent(CalendarSync.clientDated(p.day()), d -> new ArrayList<>()).add(p);
        byDay.forEach((day, places) -> {
            MutableComponent found = Component.empty();
            List<Component> tip = new ArrayList<>();
            for (LedgerPlaces.Place p : places) {
                if (!found.getSiblings().isEmpty()) found.append(", ");
                found.append(tr("diary.found_one", p.name(), PlacesPage.kind(p.kind()).getString().toLowerCase(Locale.ROOT)));
                tip.add(p.in().isEmpty() ? Component.literal(p.name()) : Component.literal(p.name() + " · ").append(tr("place_in", p.in())));
            }
            tip.add(tr("diary.to_places").copy().withStyle(ChatFormatting.GRAY));
            out.add(new Entry(day, "place", tr("diary.found", found), tip));
        });
        out.sort(Comparator.comparingLong(Entry::day).reversed());   // stable: a day's notes stay before its places
        return out;
    }

    private static List<Row> rows(Font font, List<Entry> entries) {
        List<Row> out = new ArrayList<>();
        Long day = null;
        String year = "";
        OptionalLong today = CalendarSync.clientToday();
        for (Entry e : entries) {
            if (day == null || day != e.day()) {
                if (day != null) out.add(Row.BLANK);
                day = e.day();
                boolean dated = day != LedgerNotes.UNDATED;
                String its = dated ? year(day) : "";
                Component head = !dated ? tr("diary.earlier") : today.isEmpty() ? date(day)
                        : day == today.getAsLong() ? tr("diary.today", date(day))
                        : day == today.getAsLong() - 1 ? tr("diary.yesterday", date(day)) : date(day);
                out.add(new Row(head.getVisualOrderText(), null, its.equals(year) ? "" : its, null));
                year = its;
            }
            String mark = e.mark();
            for (FormattedCharSequence line : font.split(e.text(), w() - MARGIN)) {
                out.add(new Row(line, mark, null, e.tip()));
                mark = null;
            }
        }
        return out;
    }

    /** The rows cut into columns: none opens on a blank, and no heading is left at a column's foot. */
    private static List<List<Row>> columns(List<Row> rows, int height) {
        List<List<Row>> out = new ArrayList<>();
        List<Row> column = new ArrayList<>();
        for (Row r : rows) {
            if (column.size() >= height || r.heading() && column.size() >= height - 1) {
                out.add(column);
                column = new ArrayList<>();
            }
            if (r == Row.BLANK && column.isEmpty()) continue;
            column.add(r);
        }
        if (!column.isEmpty()) out.add(column);
        return out;
    }

    /** A day of the Reckoning, "3rd of Thaw". */
    static Component date(long day) {
        CalendarDate d = WorldCalendar.reckoning().date(day);
        return Component.translatable("tooltip.exile_core.calendar.date", Reckoning.ordinal(d.day()),
                WorldCalendar.reckoning().months().get(d.month()).name());
    }

    private static String year(long day) { return WorldCalendar.reckoning().yearName(WorldCalendar.reckoning().date(day).year()); }
}
