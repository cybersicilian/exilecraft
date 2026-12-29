package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile.rules.calendar.CalendarDate;
import com.cybersicilian.exile.rules.calendar.Reckoning;
import com.cybersicilian.exile.rules.text.Search;
import com.cybersicilian.exile_core.calendar.CalendarSync;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.ledger.Diary;
import com.cybersicilian.exile_core.ledger.DiarySync;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.ledger.client.DiaryIndex.Entry;
import com.cybersicilian.exile_core.ledger.client.DiaryIndex.Tab;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Left leaf for finding a person or task, right leaf for reading, with independent scroll positions. */
final class DiaryPage {
    private static final int ROW = 24;
    private static int nextToken;
    private int token, capacity, depth;
    private boolean requested, complete, fresh;
    private final List<Diary.Line> lines = new ArrayList<>();
    private DiaryIndex index;
    private Tab tab = Tab.QUESTS;
    private final Map<Tab, Directory> directories = new EnumMap<>(Tab.class);
    private DiaryInk leaf;

    private static final class Directory extends ListSearch<Entry> {
        private List<Entry> last, result;
        private Predicate<Entry> filter;
        private String query;
        private Entry selected;
        private boolean reveal;

        Directory() { super(tr("diary.search"), Entry::words, 2); }

        private final Map<Filter<Entry>, Long> counts = new java.util.IdentityHashMap<>();

        @Override protected long count(Filter<Entry> filter, List<Entry> all) {
            return counts.computeIfAbsent(filter, key -> super.count(key, all));
        }

        @Override protected List<Entry> sift(List<Entry> all, String typed, Predicate<Entry> filters) {
            if (all != last || filters != filter || !typed.equals(query)) {
                last = all;
                query = typed;
                filter = filters;
                Search s = Search.of(typed);
                result = all.stream().filter(filters).filter(e -> s.empty() || s.findsPlain(e.words())).toList();
                if (selected == null || !result.contains(selected)) selected = result.isEmpty() ? null : result.getFirst();
                reveal = true;
            }
            return result;
        }

        void select(Entry entry) {
            if (selected != entry) scroll(1).home();
            selected = entry;
            reveal = true;
        }
    }

    private Directory directory() { return directories.computeIfAbsent(tab, ignored -> new Directory()); }
    ListSearch<?> search() { return directory(); }

    void refresh() {
        fresh = true;
        index = null;
        lines.clear();
        requested = complete = false;
        directories.clear();
        leaf = null;
    }

    void accept(DiarySync.Part part) {
        if (!requested || token != part.token() || complete) return;
        var rows = part.data().getList("rows", Tag.TAG_COMPOUND);
        for (int i = 0; i < rows.size(); i++) {
            var line = Diary.Line.read(rows.getCompound(i));
            if (line != null) lines.add(line);
        }
        complete = !part.more();
        if (!complete) PacketDistributor.sendToServer(new DiarySync.Read(token, false));
    }

    void draw(LedgerCtx c, Runnable places) {
        if (fresh && !requested) {
            requested = true;
            token = ++nextToken;
            PacketDistributor.sendToServer(new DiarySync.Read(token, true));
        }
        if (!complete) {
            c.text(tr("opening"), c.lx(), c.top(), FADED);
            return;
        }
        if (index == null) index = new DiaryIndex(c.view(), lines);
        if (tab == Tab.HISTORY || tab == Tab.HINTS) LedgerClient.notesRead();
        if (tab == Tab.HISTORY) LedgerClient.placesRead();
        tabs(c);
        Directory d = directory();
        int x = c.lx(), foot = c.bottom() - 10;
        int y = d.draw(c.g(), c.font(), x, c.top() + 21, w(), index.rows.get(tab), filters(), c.hot()) + 4;
        var kept = d.kept();
        capacity = Math.max(1, (foot - y - 3) / ROW);
        if (d.reveal && d.selected != null) d.scroll().reveal(kept.indexOf(d.selected), capacity);
        d.reveal = false;
        int from = d.scroll().from(kept.size(), capacity, x, y, w(), foot - y);
        int end = Math.min(kept.size(), from + capacity);
        if (kept.isEmpty()) {
            c.wrap(tr(d.active() ? "diary.none" : "diary.empty." + tab.name().toLowerCase(Locale.ROOT)), x, y, FADED);
            return;
        }
        for (int i = from; i < end; i++, y += ROW) {
            Entry e = kept.get(i);
            boolean selected = e == d.selected;
            boolean hover = c.mouseX() >= x && c.mouseX() < x + w() && c.mouseY() >= y && c.mouseY() < y + ROW;
            if (selected || hover) c.g().fill(x, y, x + w(), y + ROW - 1, selected ? PAPER_SHADE : 0x18744D23);
            if (selected) c.g().fill(x, y, x + 2, y + ROW - 1, RED_INK);
            if (tab == Tab.PEOPLE) {
                DiaryInk.face(c, e, x + 5, y + 3, 16);
                if (e.mark.equals("!")) DiaryInk.icon(c, "next", x + 17, y + 10, 12);
            } else DiaryInk.icon(c, DiaryInk.mark(e), x + 6, y + 4, 16);
            int indent = tab == Tab.PEOPLE ? 31 : 27;
            if (!e.tongues.isEmpty()) {
                DiaryInk.icon(c, "language", x + w() - 16, y + 5, 13);
                if (hover) c.hot().add(x + w() - 18, y, 18, ROW, () -> d.select(e),
                        List.of(tr("diary.tongues"), Component.literal(String.join(" · ", e.tongues))));
            }
            shortLine(c, e.title, x, indent, e.tongues.isEmpty() ? 2 : 19, y + 2, selected ? RED_INK : INK);
            shortLine(c, e.subtitle, x, indent, e.tongues.isEmpty() ? 2 : 19, y + 13, DiaryInk.MUTED);
            c.g().fill(x, y + ROW - 1, x + w(), y + ROW, LedgerInk.RULE);
            c.hot().add(x, y, w(), ROW, () -> d.select(e), null);
        }
        DiaryInk.sketch(c, x, y, foot, false);
        d.scroll().arrows(c.g(), c.font(), x + 3, foot, capacity, c.hot());
        c.right(tr("guides.range", from + 1, end, kept.size()).getString(), x + w(), foot, FADED);
        read(c, d, places);
    }

    private static final class Filters {
        private static final List<ListSearch.Filter<Entry>> PEOPLE = List.of(
                new ListSearch.Filter<>("who", "giver", net.minecraft.world.item.Items.WRITABLE_BOOK,
                        tr("diary.givers"), e -> e.mark.equals("!")));
        private static final List<ListSearch.Filter<Entry>> HISTORY = List.of(
                new ListSearch.Filter<>("what", "work", net.minecraft.world.item.Items.FEATHER,
                        tr("diary.done"), e -> e.mark.equals("✓")),
                new ListSearch.Filter<>("what", "place", net.minecraft.world.item.Items.MAP,
                        tr("places"), e -> e.mark.equals("⌖")));
    }

    private List<ListSearch.Filter<Entry>> filters() {
        return tab == Tab.PEOPLE ? Filters.PEOPLE : tab == Tab.HISTORY ? Filters.HISTORY : List.of();
    }

    private void tabs(LedgerCtx c) {
        int x = c.lx(), y = c.top(), cell = w() / Tab.values().length;
        for (Tab t : Tab.values()) {
            Component label = t.label();
            if (tab == t) c.g().fill(x, y, x + cell - 1, y + 14, PAPER_SHADE);
            int space = cell - c.font().width(label);
            int pad = space >= 18 ? 14 : 0;
            int left = x + (space - pad) / 2;
            if (pad > 0) DiaryInk.icon(c, switch (t) {
                case QUESTS -> "next";
                case PEOPLE -> "person";
                case HISTORY -> "book";
                case HINTS -> "hint";
            }, left, y + 1, 12);
            c.text(label, left + pad, y + 3, tab == t ? RED_INK : INK);
            c.g().fill(x, y + 14, x + cell - 1, y + 15, tab == t ? RED_INK : PAPER_EDGE);
            c.hot().add(x, y, cell, 16, () -> tab = t, null);
            x += cell;
        }
    }

    private static void shortLine(LedgerCtx c, Component text, int x, int indent, int room, int y, int colour) {
        c.text(Component.literal(GuidesPage.fit(c, text.getString(), w() - indent - room)), x + indent, y, colour);
    }

    private void read(LedgerCtx c, Directory d, Runnable places) {
        Entry e = d.selected;
        if (e == null) return;
        int x = c.rx(), foot = c.bottom() - 10, top = c.top();
        depth = Math.max(1, (foot - top - 2) / DiaryInk.LINE);
        if (leaf == null || !leaf.matches(e, d.typed())) {
            leaf = new DiaryInk(c, e, d.typed());
            d.scroll(1).home();
            if (leaf.match() >= depth) d.scroll(1).reveal(Math.max(0, leaf.match() - 2), 1);
        }
        int from = d.scroll(1).from(leaf.size(), depth, x, top, w(), foot - top);
        leaf.draw(c, from, depth, foot, this::follow);
        d.scroll(1).arrows(c.g(), c.font(), x + 3, foot, depth, c.hot());
        if (e.mark.equals("⌖")) {
            c.right(tr("diary.to_places").getString(), x + w(), foot, RED_INK);
            c.hot().add(x + 50, foot - 1, w() - 50, 11, places, null);
        } else if (leaf.size() > depth) {
            c.right(tr("guides.range", from + 1, Math.min(leaf.size(), from + depth), leaf.size()).getString(),
                    x + w(), foot, FADED);
        }
    }

    private void follow(Entry e) {
        tab = e.tab;
        var d = directory();
        if (d.active() && !d.kept().contains(e)) d.find("");
        d.select(e);
    }

    boolean key(int key) {
        if (!complete) return false;
        var d = directory();
        if (key == GLFW.GLFW_KEY_TAB) {
            d.focus(false);
            int step = net.minecraft.client.gui.screens.Screen.hasShiftDown() ? -1 : 1;
            tab = Tab.values()[Math.floorMod(tab.ordinal() + step, Tab.values().length)];
            return true;
        }
        if (d.selected == null) return false;
        if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP) {
            int at = d.kept().indexOf(d.selected) + (key == GLFW.GLFW_KEY_DOWN ? 1 : -1);
            if (at >= 0 && at < d.kept().size()) d.select(d.kept().get(at));
            return true;
        }
        if (key == GLFW.GLFW_KEY_PAGE_DOWN || key == GLFW.GLFW_KEY_PAGE_UP) {
            d.scroll(1).page(key == GLFW.GLFW_KEY_PAGE_DOWN ? depth : -depth);
            return true;
        }
        return false;
    }

    static Component lastSeen(long day) {
        var today = CalendarSync.clientToday();
        if (today.isPresent() && day == today.getAsLong()) return tr("diary.seen_today");
        if (today.isPresent() && day == today.getAsLong() - 1) return tr("diary.seen_yesterday");
        return tr("diary.seen", when(day));
    }

    static Component when(long day) {
        if (day == LedgerNotes.UNDATED) return tr("diary.earlier");
        var today = CalendarSync.clientToday();
        var d = WorldCalendar.reckoning().date(day);
        var shortDate = tr("diary.date", Reckoning.ordinal(d.day()), WorldCalendar.reckoning().months().get(d.month()).name());
        if (today.isPresent() && day == today.getAsLong()) return tr("diary.today", shortDate);
        if (today.isPresent() && day == today.getAsLong() - 1) return tr("diary.yesterday", shortDate);
        return shortDate.copy().append(", " + WorldCalendar.reckoning().yearName(WorldCalendar.reckoning().date(day).year()));
    }

    static Component date(long day) {
        CalendarDate d = WorldCalendar.reckoning().date(day);
        return Component.translatable("tooltip.exile_core.calendar.date", Reckoning.ordinal(d.day()),
                WorldCalendar.reckoning().months().get(d.month()).name());
    }
}
