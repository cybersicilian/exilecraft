package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile_core.ledger.client.GuideIndex.Entry;
import com.cybersicilian.exile_core.ledger.client.GuideIndex.Topic;
import java.util.Arrays;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** A two-page contents spread. Keep the directory and its filters while a volume is open. */
final class GuidesPage {
    private final List<Entry> books = GuideIndex.load();
    private final List<ListSearch.Filter<Entry>> filters = Arrays.stream(Topic.values())
            .map(t -> new ListSearch.Filter<Entry>("topic", t.name(), t.icon, t.label(), e -> e.topic() == t)).toList();
    final ListSearch<Entry> search = new ListSearch<>(tr("guides.find"), Entry::words, 1);
    private final GuideReferences references;
    private GuideReading reading, glossary;

    GuidesPage(LedgerScreen ledger) {
        references = new GuideReferences(ledger, books, this::open);
    }
    private final Cursor<Entry> cursor = new Cursor<>();

    /** Keep keyboard focus inside the visible page after a wheel scroll or a filter change. */
    static final class Cursor<T> {
        private int at, rows = 1;
        private T selected;

        void visible(List<T> kept, int from, int count) {
            rows = count;
            if (kept.isEmpty()) {
                at = 0;
                selected = null;
                return;
            }
            if (at < from || at >= Math.min(kept.size(), from + count) || kept.get(at) != selected)
                at = from;
            selected = kept.get(at);
        }

        boolean move(int key, List<T> kept, ListScroll scroll) {
            if (key != GLFW.GLFW_KEY_DOWN && key != GLFW.GLFW_KEY_UP) return false;
            if (!kept.isEmpty()) {
                at = Math.clamp(at + (key == GLFW.GLFW_KEY_DOWN ? 1 : -1), 0, kept.size() - 1);
                selected = kept.get(at);
                scroll.reveal(at, rows);
            }
            return true;
        }

        T selection() { return selected; }
        void select(int row, T item) { at = row; selected = item; }
    }

    ListSearch<?> activeSearch() { return reading == null ? search : reading.search; }

    void draw(LedgerCtx c) {
        if (reading != null) {
            reading.draw(c);
            return;
        }
        int x = c.lx(), right = c.rx(), top = c.top();
        c.header(Component.literal(fit(c, tr("guides.contents").getString(), w() * 4 / 5)), x);
        Component index = tr("guides.index");
        c.text(Component.literal(fit(c, index.getString(), w())), x, top + 17, RED_INK);
        c.hot().add(x, top + 16, w(), 11, () -> open(references.index()), List.of(index));
        int y = search.draw(c.g(), c.font(), right, top + 1, w(), books, filters, c.hot());
        y = Math.max(y, top + 27) + 4;
        List<Entry> kept = search.kept();
        if (kept.isEmpty()) {
            cursor.visible(kept, 0, 1);
            c.wrap(tr("guides.empty"), x, y, FADED);
            return;
        }
        int lines = Math.max(2, (c.bottom() - y - 12) / 11);
        // Reserve one line per heading, including a repeated heading at the fold. Keep subjects
        // together when the whole list fits. For longer lists guarantee the last page is reachable.
        int capacity = Math.max(1, lines - filters.size());
        int full = kept.size() <= 2 * lines ? fold(kept, 0, kept.size(), lines) : -1;
        int step = full >= 0 ? kept.size() : 2 * capacity;
        int from = search.scroll().from(kept.size(), step, x, y, right + w() - x, c.bottom() - y);
        int end = Math.min(kept.size(), from + step);
        int split = full >= 0 ? full : fold(kept, from, end, lines);
        cursor.visible(kept, from, step);
        column(c, kept, from, split, x, y);
        column(c, kept, split, end, right, y);
        search.scroll().arrows(c.g(), c.font(), x, c.bottom() - 9, step, c.hot());
        c.right(tr("guides.range", from + 1, end, kept.size()).getString(), right + w(), c.bottom() - 9, FADED);
    }

    /** Score each possible gutter in one pass. A repeated heading costs an extra line. */
    private static int fold(List<Entry> entries, int from, int end, int lines) {
        int left = 0, right = end - from;
        for (int i = from; i < end; i++)
            if (i == from || entries.get(i - 1).topic() != entries.get(i).topic()) right++;
        int best = -1, cost = Integer.MAX_VALUE;
        for (int i = from; i < end; i++) {
            boolean first = i == from || entries.get(i - 1).topic() != entries.get(i).topic();
            boolean last = i + 1 == end || entries.get(i + 1).topic() != entries.get(i).topic();
            left += first ? 2 : 1;
            right -= last ? 2 : 1;
            if (left > lines || right > lines) continue;
            int score = Math.abs(left - right) + (last ? 0 : 5);
            if (score < cost) {
                best = i + 1;
                cost = score;
            }
        }
        return best;
    }

    private void column(LedgerCtx c, List<Entry> kept, int from, int end, int left, int row) {
        for (int i = from; i < end; i++) {
            Entry book = kept.get(i);
            if (i == from || kept.get(i - 1).topic() != book.topic()) {
                c.g().pose().pushPose();
                c.g().pose().translate(left, row, 0);
                c.g().pose().scale(0.625f, 0.625f, 1f);
                c.g().renderItem(new ItemStack(book.topic().icon), 0, 0);
                c.g().pose().popPose();
                Component label = book.topic().label();
                c.text(label, left + 14, row + 1, RED_INK);
                c.g().fill(left + 19 + c.font().width(label), row + 5, left + w(), row + 6, PAPER_EDGE);
                row += 11;
            }
            if (book == cursor.selection()) {
                c.g().fill(left, row, left + w(), row + 10, PAPER_SHADE);
                c.text(Component.literal("›"), left + 3, row + 1, RED_INK);
            }
            String mod = fit(c, book.mod(), w() / 3);
            int edge = left + w() - c.font().width(mod);
            String title = fit(c, book.title().getString(), edge - left - 22);
            c.text(Component.literal(title), left + 14, row + 1, INK);
            for (int dx = left + 17 + c.font().width(title); dx < edge - 3; dx += 3)
                c.g().fill(dx, row + 7, dx + 1, row + 8, PAPER_EDGE);
            c.right(mod, left + w(), row + 1, BRASS_DARK);
            c.hot().add(left, row, w(), 10, () -> open(book), List.of(book.title(), Component.literal(book.mod())));
            row += 11;
        }
    }

    static String fit(LedgerCtx c, String text, int width) {
        return c.font().width(text) <= width ? text : c.font().plainSubstrByWidth(text, width - c.font().width("…")) + "…";
    }

    private void open(Entry entry) {
        search.focus(false);
        if (reading != null) reading.search.focus(false);
        boolean fromIndex = reading != null && reading == glossary;
        if (entry.id().equals(GuideReferences.INDEX)) {
            if (glossary == null) glossary = new GuideReading(entry, references, false, () -> reading = null);
            reading = glossary;
        } else {
            reading = new GuideReading(entry, references, fromIndex, () -> reading = fromIndex ? glossary : null);
        }
    }

    boolean scroll(double x, double y, double dy) {
        return reading != null && reading.scroll(x, y, dy);
    }

    boolean key(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (reading != null) reading.chooseSelected();
            else if (cursor.selection() != null) open(cursor.selection());
            return true;
        }
        if (activeSearch().keyPressed(key, scan, modifiers)) return true;
        return reading != null ? reading.key(key) : cursor.move(key, search.kept(), search.scroll());
    }
}
