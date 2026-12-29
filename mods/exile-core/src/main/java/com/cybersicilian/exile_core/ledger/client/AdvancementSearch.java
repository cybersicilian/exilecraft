package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.AdvancementsPage.fit;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.BRASS_DARK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile.rules.text.Search;
import com.cybersicilian.exile_core.ledger.client.ProgressIndex.Role;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

/** Search the active chart set. The queue can also resolve a goal in the public planning index. */
final class AdvancementSearch extends ListSearch<AdvancementSearch.Hit> {
    record Hit(AdvancementNode root, AdvancementNode node, Role role, boolean earned) {
        ResourceLocation id() { return node.holder().id(); }
        DisplayInfo display() { return node.holder().value().display().orElseThrow(); }
        Component chapter() { return root.holder().value().display().orElseThrow().getTitle(); }
        String words() {
            StringBuilder text = new StringBuilder(chapter().getString()).append(' ').append(display().getDescription().getString());
            var requirements = node.holder().value().requirements();
            if (requirements.size() >= 2 || node.parent() == null) {
                for (var group : requirements.requirements()) for (String name : group)
                    text.append(' ').append(AdvancementsPage.criterion(node.holder(), name).getString());
            }
            if (node.parent() == null) {
                var guide = AdvancementGuide.get();
                for (var gate : guide.links(id(), "c0")) text.append(' ').append(guide.title(gate).getString());
            }
            return Search.plain(text.toString());
        }
    }

    private final List<Filter<Hit>> filters = List.of(
            new Filter<>("state", "todo", Items.WRITABLE_BOOK, tr("advancements.todo"), h -> !h.earned()),
            new Filter<>("state", "earned", Items.WRITTEN_BOOK, tr("advancements.earned"), Hit::earned),
            new Filter<>("role", "route", Items.COMPASS, tr("advancements.main"), h -> h.role() == Role.MAIN),
            new Filter<>("role", "choice", Items.SHEARS, tr("advancements.choice"), h -> h.role() == Role.CHOICE),
            new Filter<>("role", "side", Items.FEATHER, tr("advancements.side"), h -> h.role() == Role.SIDE));
    private final List<Hit> rows = new ArrayList<>();
    private final Map<ResourceLocation, Hit> revealed = new HashMap<>();
    private final Map<Hit, String> titles = new HashMap<>(), details = new HashMap<>();
    private final Consumer<Hit> choose;
    private Language language;
    private final Map<Filter<Hit>, Long> totals = new HashMap<>();
    private int cursor, seen;
    private boolean modified = true;
    private boolean queue, folded;
    private int revision;

    boolean queued() { return queue; }
    boolean showing() { return active() && !folded; }

    /** Picking a hit gives the full leaf back to the entry. Refocus to resume at the same hit. */
    void fold() {
        if (queue) queue(false);
        folded = true;
        focus(false);
    }

    @Override public void focus(boolean here) {
        super.focus(here);
        if (here) folded = false;
    }
    @Override public boolean active() { return queue || super.active(); }

    void queue(boolean on) {
        find("");
        queue = on;
        dirty = reveal = true;
        cursor = 0;
    }
    private boolean dirty = true, reveal = true;

    AdvancementSearch(Consumer<Hit> choose) {
        super(tr("advancements.find"), Hit::words, 1);
        this.choose = choose;
    }

    Hit lookup(ResourceLocation id) {
        Hit known = revealed.get(id);
        if (known != null) return known;
        var guide = AdvancementGuide.get();
        var node = guide.node(id);
        if (node == null) return null;
        var root = guide.node(guide.chapter(id));
        for (var r : guide.roots()) if (r.node() == root)
            return new Hit(root, node, r.entry().role(node), guide.done(id));
        return null;
    }

    /** Compare identities during the normal index walk. Translate only when someone actually searches. */
    void begin() { seen = 0; }

    void reload() { modified = true; }

    @Override protected long count(Filter<Hit> f, List<Hit> all) {
        return totals.computeIfAbsent(f, key -> super.count(key, all));
    }

    void record(ProgressIndex.Root tab, AdvancementNode node, boolean earned) {
        if (seen < rows.size()) {
            Hit old = rows.get(seen);
            if (old.node() == node && old.root() == tab.node() && old.earned() == earned) {
                seen++;
                return;
            }
            rows.subList(seen, rows.size()).clear();
        }
        rows.add(new Hit(tab.node(), node, tab.entry().role(node), earned));
        modified = true;
        seen++;
    }

    void finish() {
        if (seen < rows.size()) {
            rows.subList(seen, rows.size()).clear();
            modified = true;
        }
        if (language != Language.getInstance()) {
            language = Language.getInstance();
            modified = true;
        }
        if (!modified) return;
        modified = false;
        dirty = true;
        totals.clear();
        revealed.clear();
        for (Hit hit : rows) revealed.put(hit.id(), hit);
        titles.clear();
        details.clear();
        discardResults();
    }

    @Override protected void changed() {
        super.changed();
        queue = folded = false;
        dirty = reveal = true;
        cursor = 0;
    }

    @Override protected List<Hit> sift(List<Hit> all, String typed, Predicate<Hit> filter) {
        if (queue && revision != AdvancementTracker.QUEUE.revision()) dirty = true;
        if (!dirty) return kept();
        dirty = false;
        if (queue) {
            revision = AdvancementTracker.QUEUE.revision();
            return AdvancementTracker.QUEUE.list().stream().map(this::lookup).filter(java.util.Objects::nonNull).toList();
        }
        if (!active()) return List.of();
        Search query = Search.of(typed);
        List<Hit> primary = new ArrayList<>(), related = new ArrayList<>();
        for (Hit hit : all) {
            if (!filter.test(hit)) continue;
            if (query.empty()) { primary.add(hit); continue; }
            String title = titles.computeIfAbsent(hit, h -> Search.plain(h.display().getTitle().getString()));
            if (query.findsPlain(title)) primary.add(hit);
            else if (query.findsPlain(details.computeIfAbsent(hit, h -> title + " " + h.words()))) related.add(hit);
        }
        primary.addAll(related);
        return primary;
    }

    int line(LedgerCtx c) {
        return draw(c.g(), c.font(), c.lx(), c.top() + 2, w(), rows, filters, c.hot()) + 1;
    }

    /** Keep room below the hits for the current entry and its controls. */
    int results(LedgerCtx c, int y, AdvancementNode reading) {
        int slots = Math.clamp((c.bottom() - y - 184) / 17, 3, 6);
        int x = c.lx();
        List<Hit> matches = kept();
        if (matches.isEmpty()) {
            scroll().from(0, 1, x, y, w(), 17);
            c.text(tr(queue ? "advancements.no_goals" : "advancements.no_match"), x, y + 4, BRASS_DARK);
            return y + 20;
        }
        int capacity = Math.min(slots, matches.size());
        cursor = Math.min(cursor, matches.size() - 1);
        if (reveal) scroll().reveal(cursor, capacity);
        reveal = false;
        boolean overflow = capacity < matches.size();
        int end = y + 17 * capacity + (overflow ? 13 : 0);
        int first = scroll().from(matches.size(), capacity, x, c.top(), w(), end - c.top());
        cursor = Math.clamp(cursor, first, first + capacity - 1);
        if (overflow) {
            int right = x + w();
            c.right((first + 1) + "–" + (first + capacity) + " / " + matches.size(), right - 50, y, BRASS_DARK);
            scroll().arrows(c.g(), c.font(), right - 39, y, capacity, c.hot());
            y += 13;
        }
        for (int i = first; i < first + capacity; i++, y += 17) {
            Hit hit = matches.get(i);
            int row = i;
            boolean on = i == cursor;
            if (on) AdvancementChart.ribbon(c.g(), x, y, w(), 16);
            int ink = on ? LedgerScreen.PAPER : INK;
            if (queue) c.text(Component.literal(Integer.toString(i + 1)), x + 3, y + 4, ink);
            else if (hit.earned()) AdvancementChart.check(c.g(), x + 7, y + 7, on ? ink : RED_INK);
            else LedgerInk.outline(c.g(), x + 4, y + 4, 7, 7, on ? ink : BRASS_DARK);
            LedgerInk.smallItem(c.g(), hit.display().getIcon(), x + 15, y + 4);
            c.text(fit(c, hit.display().getTitle(), w() - 108), x + 28, y + 4, ink);
            Component chapter = fit(c, hit.chapter(), 64);
            c.right(chapter.getString(), x + w() - 12, y + 4, on ? ink : BRASS_DARK);
            if (reading == hit.node()) c.g().fill(x - 3, y + 2, x - 1, y + 14, RED_INK);
            c.hot().add(x, y, w(), 17, () -> { cursor = row; choose.accept(hit); },
                    List.of(hit.display().getTitle(), hit.chapter(), AdvancementChart.label(hit.role()), hit.display().getDescription()));
        }
        return y + 3;
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (showing() || focused() || (active() && key == GLFW.GLFW_KEY_ESCAPE)) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                find("");
                focus(false);
                return true;
            }
            if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
                if (!kept().isEmpty()) cursor = Math.clamp(cursor + (key == GLFW.GLFW_KEY_UP ? -1 : 1), 0, kept().size() - 1);
                reveal = true;
                return true;
            }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                if (!dirty && cursor < kept().size()) choose.accept(kept().get(cursor));
                return true;
            }
        }
        return super.keyPressed(key, scan, modifiers);
    }
}
