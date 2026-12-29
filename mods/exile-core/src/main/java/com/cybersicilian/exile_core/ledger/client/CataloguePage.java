package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;

import com.cybersicilian.exile.rules.recipes.Query;
import com.cybersicilian.exile_core.recipes.Catalogue;
import com.cybersicilian.exile_core.recipes.Catalogue.Entry;
import com.cybersicilian.exile_core.recipes.Jotter;
import com.cybersicilian.exile_core.recipes.MakeNow;
import com.cybersicilian.exile_core.recipes.Thing;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Every thing the character has met, to look up: searched and filtered on the left page, and on the right the things
 * marked, what can be made now where the Ledger was opened, and what was looked up last.
 */
final class CataloguePage extends ThingPage {
    /** Keep search preferences across connections. Drop the rows from the previous world. */
    private static final Lines LINES = new Lines();

    /**
     * The search over the Catalogue: it reads a {@link Query}, over as many frames as its words take. The filters on ride
     * the same scan, so each entry is tested once within the frame's slice (#3083); a new query, a new set of filters
     * (a new compiled predicate) or a new list (things met, a reload) starts the scan over.
     */
    static final class Lines extends ListSearch<Entry> {
        private static final long COUNT_SLICE_NS = 2_000_000;
        private static final int CHECK_STEP = 64;
        private Catalogue.Sift sift;
        private Query query = Query.of("");
        private Predicate<Entry> keeping;
        private List<Entry> counted;
        private int countedGen = -1, countCursor;
        private List<Filter<Entry>> countedFilters;
        private final Map<String, Long> counts = new HashMap<>();

        Lines() { super(Component.translatable("exile_core.recipes.search"), Entry::name, 1); }

        @Override
        protected void discardResults() {
            super.discardResults();
            sift = null;
            keeping = null;
            counted = null;
            countedFilters = null;
            countedGen = -1;
            countCursor = 0;
            counts.clear();
        }

        @Override
        protected List<Entry> sift(List<Entry> all, String typed, Predicate<Entry> filters) {
            Query asked = Query.of(typed);
            Predicate<Entry> keep = narrowing() ? filters : null;
            if (sift == null || !sift.over(all) || !query.equals(asked) || keep != keeping) {
                query = asked;
                keeping = keep;
                sift = new Catalogue.Sift(all, asked, keep);
            }
            return sift.found();
        }

        /** Advances filter counts over newly arrived entries in one shared pass inside {@value #COUNT_SLICE_NS} ns (#3074). */
        void stepCounts(List<Entry> all, List<Filter<Entry>> filters) {
            int gen = Catalogue.generation();
            if (all != counted || gen != countedGen || filters != countedFilters) {
                counts.clear();
                for (Filter<Entry> f : filters) counts.put(f.key(), 0L);
                counted = all;
                countedGen = gen;
                countedFilters = filters;
                countCursor = 0;
            }
            if (countCursor >= all.size()) return;
            long until = net.minecraft.Util.getNanos() + COUNT_SLICE_NS;
            int checked = 0;
            while (countCursor < all.size()) {
                Entry e = all.get(countCursor++);
                for (Filter<Entry> f : filters) {
                    if (f.keeps().test(e)) counts.merge(f.key(), 1L, Long::sum);
                }
                if ((++checked & (CHECK_STEP - 1)) == 0 && net.minecraft.Util.getNanos() >= until) return;
            }
        }

        @Override
        protected long count(Filter<Entry> f, List<Entry> all) {
            if (all == counted && Catalogue.generation() == countedGen) {
                return counts.getOrDefault(f.key(), 0L);
            }
            return super.count(f, all);
        }
    }

    private final CatalogueGroups groups = new CatalogueGroups();
    private final ListScroll now = new ListScroll();

    CataloguePage(LedgerScreen book) { super(book); }

    static ListSearch<Entry> search() { return LINES; }

    static void disconnected() { LINES.discardResults(); }

    private static final List<ListSearch.Filter<Entry>> FILTERS = List.of(
            filter("gear", Items.IRON_PICKAXE, t -> !t.stack().isEmpty() && (t.stack().has(DataComponents.MAX_DAMAGE) || t.stack().has(DataComponents.TOOL))),
            filter("food", Items.BREAD, t -> t.stack().has(DataComponents.FOOD)),
            filter("blocks", Items.BRICKS, t -> t.stack().getItem() instanceof BlockItem),
            filter("fluids", Items.WATER_BUCKET, t -> !t.fluid().isEmpty()));

    private static ListSearch.Filter<Entry> filter(String id, net.minecraft.world.level.ItemLike icon, Predicate<Thing> keeps) {
        return new ListSearch.Filter<>("kind", id, icon, tr("filter." + id), e -> keeps.test(e.thing));
    }

    static net.minecraft.network.chat.MutableComponent tr(String key, Object... args) { return Component.translatable("exile_core.recipes." + key, args); }

    @Override
    protected void write(LedgerCtx c) {
        int w = LedgerCtx.w();
        c.header(tr("catalogue"), c.lx());
        if (!com.cybersicilian.exile_core.recipes.RecipeBook.isWarmed()) {
            com.cybersicilian.exile_core.recipes.RecipeBook.warmStep(net.minecraft.Util.getNanos() + 1_500_000L);
        }
        List<Entry> entries = Catalogue.all();
        LINES.stepCounts(entries, FILTERS);
        int y = LINES.draw(c.g(), c.font(), c.lx(), c.top() + 20, w, entries, FILTERS, c.hot());
        List<Entry> kept = LINES.kept();
        if (kept.isEmpty()) c.text(tr("none"), c.lx(), y + 4, FADED);
        if (LINES.typed().isBlank()) browse(c, kept, y, w);
        else grid(c, new Shown(kept), c.lx(), y, w, c.bottom() - y, LINES.scroll());

        y = section(c, tr("marked"), Jotter.marks(), c.top(), 3, "marked.none");
        y = section(c, tr("looked"), Jotter.looked(), y, 1, null);
        List<Thing> make = MakeNow.at(book.parent());
        if (make.isEmpty()) return;
        c.header(tr("now"), c.rx(), y);
        grid(c, make, c.rx(), y + 20, w, c.bottom() - y - 20, now);
    }

    /** A cover is a disclosure, never a recipe or a creative stack. All members keep normal controls. */
    private void browse(LedgerCtx c, List<Entry> entries, int y, int w) {
        var rows = groups.step(entries);
        int cols = Math.max(1, w / CELL), h = c.bottom() - y, lines = Math.max(1, h / CELL);
        int start = LINES.scroll().from((rows.size() + cols - 1) / cols, lines, c.lx(), y, w, h) * cols;
        for (int i = start; i < Math.min(rows.size(), start + cols * lines); i++) {
            int x = c.lx() + (i - start) % cols * CELL, top = y + (i - start) / cols * CELL;
            Thing t = rows.get(i).thing;
            if (rows.choices(i) < 2) {
                thing(c, t, x + 1, top + 1, List.of());
                continue;
            }
            boolean open = rows.expanded(i);
            t.draw(c.g(), x + 1, top + 1);
            c.g().pose().pushPose();
            c.g().pose().translate(0, 0, 210);
            c.g().fill(x + 10, top + 10, x + 18, top + 18, 0xff3a2a1a);
            c.g().fill(x + 11, top + 13, x + 17, top + 15, 0xffffedbb);
            if (!open) c.g().fill(x + 13, top + 11, x + 15, top + 17, 0xffffedbb);
            c.g().pose().popPose();
            int row = i;
            c.hot().add(x, top, CELL, CELL, () -> {
                int cover = rows.toggleAndLocate(row);
                int last = Math.min(cover + rows.choices(cover), (cover / cols + lines) * cols - 1);
                if (rows.expanded(cover)) LINES.scroll().reveal(last / cols, lines);
                LINES.scroll().reveal(cover / cols, lines);
            },
                    List.of(t.name(), tr(open ? "fold" : "unfold", rows.choices(i))));
        }
    }

    /** A headed grid of at most so many rows; returns the y under it. */
    private int section(LedgerCtx c, Component title, List<Thing> things, int y, int rows, String none) {
        if (things.isEmpty() && none == null) return y;
        c.header(title, c.rx(), y);
        y += 20;
        if (things.isEmpty()) return c.wrap(tr(none, RecipeKeys.MARK.getTranslatedKeyMessage()), c.rx(), y, FADED) + 6;
        int cols = LedgerCtx.w() / CELL;
        rows = Math.min(rows, (things.size() + cols - 1) / cols);
        grid(c, things, c.rx(), y, LedgerCtx.w(), rows * CELL, new ListScroll());
        return y + rows * CELL + 6;
    }

    @Override
    boolean scrolled(double mx, double my, double dy) { return now.scrolled(mx, my, dy); }

    /** The entries as their things, without copying the list each frame. */
    private static final class Shown extends java.util.AbstractList<Thing> {
        private final List<Entry> entries;

        Shown(List<Entry> entries) { this.entries = entries; }

        @Override
        public Thing get(int i) { return entries.get(i).thing; }

        @Override
        public int size() { return entries.size(); }
    }
}
