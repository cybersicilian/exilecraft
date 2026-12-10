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
    /** Kept while the game runs, so the Catalogue opens where it was left. */
    private static final Lines LINES = new Lines();

    /** The search over the Catalogue: it reads a {@link Query}, over as many frames as its words take. */
    static final class Lines extends ListSearch<Entry> {
        private Catalogue.Sift sift;
        private Query query = Query.of("");
        private List<Entry> narrowed, counted;
        private int found;
        private final Map<String, Long> counts = new HashMap<>();
        private boolean narrows;

        Lines() { super(Component.translatable("exile_core.recipes.search"), Entry::name, 1); }

        @Override
        protected List<Entry> sift(List<Entry> all, String typed, Predicate<Entry> filters) {
            if (sift == null || !sift.over(all) || !query.equals(Query.of(typed))) {
                query = Query.of(typed);
                sift = new Catalogue.Sift(all, query);
                narrowed = null;
            }
            List<Entry> now = sift.found();
            if (!narrows) return now;
            if (narrowed == null || found != now.size()) {
                narrowed = now.stream().filter(filters).toList();
                found = now.size();
            }
            return narrowed;
        }

        @Override
        protected long count(Filter<Entry> f, List<Entry> all) {
            if (all != counted) counts.clear();
            counted = all;
            return counts.computeIfAbsent(f.key(), k -> super.count(f, all));
        }

        @Override
        protected void changed() {
            super.changed();
            narrows = narrowing();
            narrowed = null;
        }
    }

    private final ListScroll now = new ListScroll();

    CataloguePage(LedgerScreen book) { super(book); }

    static ListSearch<Entry> search() { return LINES; }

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
        int y = LINES.draw(c.g(), c.font(), c.lx(), c.top() + 20, w, Catalogue.all(), FILTERS, c.hot());
        List<Entry> kept = LINES.kept();
        if (kept.isEmpty()) c.text(tr("none"), c.lx(), y + 4, FADED);
        grid(c, new Shown(kept), c.lx(), y, w, c.bottom() - y, LINES.scroll());

        y = section(c, tr("marked"), Jotter.marks(), c.top(), 3, "marked.none");
        y = section(c, tr("looked"), Jotter.looked(), y, 1, null);
        List<Thing> make = MakeNow.at(book.parent());
        if (make.isEmpty()) return;
        c.header(tr("now"), c.rx(), y);
        grid(c, make, c.rx(), y + 20, w, c.bottom() - y - 20, now);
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
