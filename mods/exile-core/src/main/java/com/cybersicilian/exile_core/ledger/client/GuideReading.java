package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.GuidesPage.fit;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.ledger.client.GuideBook.Section;
import com.cybersicilian.exile_core.ledger.client.GuideReferences.Link;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** The left leaf indexes an entire volume. The right leaf wraps one chapter over as many pages as needed. */
final class GuideReading {
    private record Position(int chapter, int page) {}
    private record Line(FormattedCharSequence words, Runnable action, List<Component> tip) {}

    private final Map<String, List<Link>> lessons = new HashMap<>();

    private List<Link> lessons(Section section) {
        return lessons.computeIfAbsent(section.id(), id -> references.lessons(entry, section));
    }

    final ListSearch<Section> search = new ListSearch<>(tr("guides.search"), s -> s.title() + " " + s.text(), 1);
    private final GuideBook book;
    private final GuideReferences references;
    private final GuideIndex.Entry entry;
    private final List<Section> alphabetical;
    private boolean byName;
    private final boolean ordered;
    private final Component title;
    private final Runnable contents;
    private final boolean fromIndex;
    private final Map<String, Integer> index = new HashMap<>();
    private final ArrayDeque<Position> trail = new ArrayDeque<>();
    private final List<Line> lines = new ArrayList<>();
    private final List<ItemStack> icons = new ArrayList<>();
    private int chapter, page, pages, width, wrapped = -1;
    private boolean reveal;
    private final GuidesPage.Cursor<Section> cursor = new GuidesPage.Cursor<>();

    GuideReading(GuideIndex.Entry entry, GuideReferences references, boolean fromIndex, Runnable contents) {
        this.entry = entry;
        this.fromIndex = fromIndex;
        this.references = references;
        this.contents = contents;
        this.title = entry.title();
        this.book = new GuideBook(new GuideSource(), entry.id().getNamespace());
        try {
            entry.reader().read(book);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            ExileCore.LOGGER.warn("Could not finish reading journal guide {}", entry.id(), ex);
        }
        book.end();
        alphabetical = book.sections.stream().sorted(GuideBook.ALPHABETICAL).toList();
        // Reference volumes have no step sequence. Start them in the player's alphabet.
        if (List.of("create", "alexsmobs", "wildernature", "aether").contains(entry.id().getNamespace()))
            book.sections.sort(GuideBook.ALPHABETICAL);
        ordered = !alphabetical.equals(book.sections);
        for (int i = 0; i < book.sections.size(); i++) index.put(book.sections.get(i).id(), i);
    }

    private void heading(LedgerCtx c, Component text, int x, int space) {
        c.header(Component.literal(fit(c, text.getString(), space * 4 / 5)), x);
        c.hot().add(x, c.top(), space, 13, null, List.of(text));
    }

    void draw(LedgerCtx c) {
        int x = c.lx(), bottom = c.bottom() - 10;
        heading(c, title, x, ordered ? w() - 30 : w());
        if (ordered) {
            c.right(byName ? "1–9" : "A–Z", x + w(), c.top() + 2, RED_INK);
            c.hot().add(x + w() - 27, c.top(), 27, 12, () -> {
                byName = !byName;
                search.scroll().home();
            }, List.of(tr(byName ? "guides.sequence" : "guides.alphabetical")));
        }
        Component back = tr(fromIndex ? "guides.to_index" : "guides.back");
        c.right(back.getString(), x + w(), bottom, RED_INK);
        int bw = c.font().width(back);
        c.hot().add(x + w() - bw, bottom - 1, bw, 11, contents, null);
        if (book.sections.isEmpty()) {
            c.wrap(tr("guides.failed"), x, c.top() + 22, FADED);
            return;
        }
        int y = search.draw(c.g(), c.font(), x, c.top() + 20, w(), byName ? alphabetical : book.sections, List.of(), c.hot()) + 4;
        List<Section> kept = search.kept();
        int rows = Math.max(1, (bottom - y - 3) / 12);
        Section current = book.sections.get(chapter);
        if (reveal) {
            int at = kept.indexOf(current);
            if (at >= 0) {
                cursor.select(at, current);
                search.scroll().reveal(at, rows);
            }
            reveal = false;
        }
        int from = search.scroll().from(kept.size(), rows, x, y, w(), bottom - y);
        cursor.visible(kept, from, rows);
        if (kept.isEmpty()) c.wrap(tr("guides.none"), x, y, FADED);
        for (int i = from; i < Math.min(kept.size(), from + rows); i++, y += 12) {
            Section s = kept.get(i);
            int n = index.get(s.id());
            if (s == current) c.g().fill(x, y - 2, x + w(), y + 9, PAPER_SHADE);
            if (s == cursor.selection()) c.g().fill(x, y - 2, x + 2, y + 9, RED_INK);
            c.right(Integer.toString(n + 1), x + 23, y, BRASS_DARK);
            List<Link> films = lessons(s);
            int play = films.isEmpty() ? 0 : 15;
            c.text(Component.literal((s == current ? "› " : "  ") + fit(c, s.title(), w() - 40 - play)),
                    x + 27, y, s == current ? RED_INK : INK);
            c.hot().add(x, y - 1, w() - play, 11, () -> select(n, 0), List.of(Component.literal(s.title())));
            if (play > 0) {
                c.right("▶", x + w() - 2, y, RED_INK);
                c.hot().add(x + w() - play, y - 1, play, 11, () -> {
                    if (s != current) select(n, 0);
                    films.getFirst().action().run();
                }, List.of(tr("guides.scene.watch"), films.getFirst().label()));
            }
        }
        search.scroll().arrows(c.g(), c.font(), x, bottom, rows, c.hot());
        if (!trail.isEmpty()) {
            c.text(Component.literal("↶"), x + 52, bottom, RED_INK);
            c.hot().add(x + 48, bottom - 1, 17, 11, this::back, List.of(tr("guides.previous")));
        }
        drawText(c, current, bottom);
    }

    private void layout(LedgerCtx c, Section current) {
        lines.clear();
        icons.clear();
        width = w();
        wrapped = chapter;
        for (String item : current.items()) {
            ResourceLocation id = ResourceLocation.tryParse(item);
            if (id != null && icons.size() < width / 18)
                BuiltInRegistries.ITEM.getOptional(id).ifPresent(i -> icons.add(new ItemStack(i)));
        }
        // Let long lesson names and multiple links paginate with the text. Ponder has its own pinned control.
        if (!entry.id().equals(GuideReferences.PONDER)) {
            for (Link film : lessons(current)) {
                var title = Component.literal("▶ ").append(film.label());
                for (var line : c.font().split(title, width))
                    lines.add(new Line(line, film.action(), List.of(tr("guides.scene.watch"), film.label())));
            }
        }
        for (var line : c.font().split(Component.literal(current.text()), width)) lines.add(new Line(line, null, null));
        for (String ref : current.links()) {
            Integer target = index.get(ref);
            if (target == null || target == chapter) continue;
            String label = "→ " + book.sections.get(target).title();
            for (var line : c.font().split(Component.literal(label), width)) lines.add(new Line(line, () -> {
                trail.push(new Position(chapter, page));
                select(target, 0);
            }, null));
        }
    }

    private void drawText(LedgerCtx c, Section current, int bottom) {
        if (wrapped != chapter || width != w()) layout(c, current);
        Runnable receipt = book.onRead.remove(current.id());
        if (receipt != null) receipt.run();
        int x = c.rx(), y = c.top() + 20;
        heading(c, Component.literal(current.title()), x, w());
        y = references.draw(c, entry, current, book.creatures.get(current.id()), y);
        for (int i = 0; i < icons.size(); i++) {
            ItemStack item = icons.get(i);
            c.g().renderItem(item, x + 18 * i, y);
            references.recipe(c, item, x + 18 * i, y);
        }
        if (!icons.isEmpty()) y += 20;
        int lineHeight = c.font().lineHeight + 2;
        int count = Math.max(1, (bottom - y - 2) / lineHeight);
        pages = Math.max(1, Math.ceilDiv(lines.size(), count));
        page = Math.min(page, pages - 1);
        for (int i = page * count; i < Math.min(lines.size(), (page + 1) * count); i++, y += lineHeight) {
            Line line = lines.get(i);
            c.g().drawString(c.font(), line.words(), x, y, line.action() != null ? RED_INK : INK, false);
            if (line.action() != null) c.hot().add(x, y, width, lineHeight, line.action(), line.tip());
        }
        if (page > 0 || chapter > 0) {
            c.text(Component.literal("◀"), x, bottom, RED_INK);
            c.hot().add(x, bottom - 1, 20, 11, () -> turn(-1), null);
        }
        if (page + 1 < pages || chapter + 1 < book.sections.size()) {
            c.right("▶", x + w(), bottom, RED_INK);
            c.hot().add(x + w() - 20, bottom - 1, 20, 11, () -> turn(1), null);
        }
        String number = (chapter + 1) + " / " + book.sections.size();
        if (pages > 1) number += "   ·   " + (page + 1) + " / " + pages;
        c.g().drawCenteredString(c.font(), number, x + w() / 2, bottom, FADED);
    }

    void chooseSelected() {
        search.focus(false);
        if (cursor.selection() != null) select(index.get(cursor.selection().id()), 0);
    }

    private void select(int n, int offset) {
        chapter = n;
        page = offset;
        reveal = true;
    }

    private void back() {
        if (trail.isEmpty()) contents.run();
        else {
            Position previous = trail.pop();
            select(previous.chapter(), previous.page());
        }
    }

    private void turn(int by) {
        if (wrapped != chapter) return;
        if (page + by >= 0 && page + by < pages) page += by;
        else if (chapter + by >= 0 && chapter + by < book.sections.size())
            select(chapter + by, by > 0 ? 0 : Integer.MAX_VALUE);
    }

    boolean scroll(double x, double y, double dy) {
        if (!search.scrolled(x, y, dy)) turn(dy < 0 ? 1 : -1);
        return true;
    }

    boolean key(int key) {
        if (cursor.move(key, search.kept(), search.scroll())) return true;
        if (key == GLFW.GLFW_KEY_SPACE && !book.sections.isEmpty()) {
            List<Link> films = lessons(book.sections.get(chapter));
            if (films.isEmpty()) return false;
            films.getFirst().action().run();
            return true;
        }
        switch (key) {
            case GLFW.GLFW_KEY_ESCAPE, GLFW.GLFW_KEY_BACKSPACE -> back();
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_PAGE_DOWN -> turn(1);
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_PAGE_UP -> turn(-1);
            default -> { return false; }
        }
        return true;
    }
}
