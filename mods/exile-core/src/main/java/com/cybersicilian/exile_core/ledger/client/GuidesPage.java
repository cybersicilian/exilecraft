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

/** A two-page contents spread. A title opens its own reader. Written guides stay on the paper,
 * with a second contents list for jumping straight to a chapter. */
final class GuidesPage {
    private static final int LINE = 13;
    private final List<Entry> books = GuideIndex.load();
    private final List<ListSearch.Filter<Entry>> filters = Arrays.stream(Topic.values())
            .map(t -> new ListSearch.Filter<Entry>("topic", t.name(), t.icon, t.label(), e -> e.topic() == t)).toList();
    final ListSearch<Entry> search = new ListSearch<>(tr("guides.find"), Entry::words, 1);
    private final ListScroll chapters = new ListScroll();
    private Entry written;
    private int page, pages;
    private Runnable first;
    private int chapterRows;

    void draw(LedgerCtx c) {
        first = null;
        if (written != null) {
            read(c);
            return;
        }
        int x = c.lx(), right = c.rx(), top = c.top();
        c.header(tr("guides.contents"), x);
        int y = search.draw(c.g(), c.font(), right, top + 1, w(), books, filters, c.hot());
        y = Math.max(y, top + 18) + 4;
        List<Entry> kept = search.kept();
        if (kept.isEmpty()) {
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
        column(c, kept, from, split, x, y);
        column(c, kept, split, end, right, y);
        Entry lead = kept.get(from);
        first = () -> open(c, lead);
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
            String mod = fit(c, book.mod(), w() / 3);
            int edge = left + w() - c.font().width(mod);
            String title = fit(c, book.title().getString(), edge - left - 22);
            c.text(Component.literal(title), left + 14, row + 1, INK);
            for (int dx = left + 17 + c.font().width(title); dx < edge - 3; dx += 3)
                c.g().fill(dx, row + 7, dx + 1, row + 8, PAPER_EDGE);
            c.right(mod, left + w(), row + 1, BRASS_DARK);
            c.hot().add(left, row, w(), 10, () -> open(c, book), List.of(book.title(), Component.literal(book.mod())));
            row += 11;
        }
    }

    private static String fit(LedgerCtx c, String text, int width) {
        return c.font().width(text) <= width ? text : c.font().plainSubstrByWidth(text, width - c.font().width("…")) + "…";
    }

    private void open(LedgerCtx c, Entry entry) {
        search.focus(false);
        if (entry.chapters().isEmpty()) {
            GuideReturn.open(c, entry);
            return;
        }
        written = entry;
        page = 1;
        chapters.home();
        pages = entry.chapters().size();
    }

    private void read(LedgerCtx c) {
        int x = c.lx(), y = c.top() + 21;
        c.header(written.title(), x);
        int rows = Math.max(1, (c.bottom() - y - 14) / LINE);
        chapterRows = rows;
        int from = chapters.from(pages, rows, x, y, w(), c.bottom() - y);
        for (int i = from; i < Math.min(pages, from + rows); i++, y += LINE) {
            int n = i + 1;
            Component title = written.chapters().get(i).title();
            c.right(Integer.toString(n), x + 16, y, BRASS_DARK);
            c.text(Component.literal((n == page ? "› " : "  ") + fit(c, title.getString(), w() - 34)), x + 21, y, n == page ? RED_INK : INK);
            c.hot().add(x, y - 1, w(), 11, () -> page = n, List.of(title));
        }
        y = c.bottom() - 10;
        chapters.arrows(c.g(), c.font(), x, y, rows, c.hot());
        Component back = tr("guides.back");
        c.right(back.getString(), x + w(), y, RED_INK);
        int bw = c.font().width(back);
        c.hot().add(x + w() - bw, y - 1, bw, 11, () -> written = null, null);
        x = c.rx();
        c.header(written.chapters().get(page - 1).title(), x);
        c.wrap(written.chapters().get(page - 1).text(), x, c.top() + 23, INK);
        if (page > 1) {
            c.text(Component.literal("◀"), x, y, RED_INK);
            c.hot().add(x, y - 1, 20, 11, () -> turn(-1), null);
        }
        if (page < pages) {
            c.right("▶", x + w(), y, RED_INK);
            c.hot().add(x + w() - 20, y - 1, 20, 11, () -> turn(1), null);
        }
        c.g().drawCenteredString(c.font(), page + " / " + pages, x + w() / 2, y, FADED);
    }

    private void turn(int by) {
        page = Math.clamp(page + by, 1, pages);
        chapters.reveal(page - 1, chapterRows);
    }

    boolean scroll(double x, double y, double dy) {
        if (written == null) return false;
        if (!chapters.scrolled(x, y, dy)) turn(dy < 0 ? 1 : -1);
        return true;
    }

    boolean reading() { return written != null; }

    boolean key(int key) {
        if (!reading()) {
            if (first == null || (key != GLFW.GLFW_KEY_ENTER && key != GLFW.GLFW_KEY_KP_ENTER)) return false;
            first.run();
            return true;
        }
        switch (key) {
            case GLFW.GLFW_KEY_ESCAPE, GLFW.GLFW_KEY_BACKSPACE -> written = null;
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_DOWN -> turn(1);
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_UP -> turn(-1);
            default -> { return false; }
        }
        return true;
    }
}
