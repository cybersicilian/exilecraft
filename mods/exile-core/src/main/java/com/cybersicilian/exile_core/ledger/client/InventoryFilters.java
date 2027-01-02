package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.CataloguePage.tr;

import com.cybersicilian.exile.rules.recipes.Query;
import com.cybersicilian.exile_core.recipes.Catalogue;
import com.cybersicilian.exile_core.recipes.Catalogue.Entry;
import com.cybersicilian.exile_core.recipes.Jotter;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** One set of filter definitions and controls. Nearby owns its selection, Recipes mirrors the Ledger. */
public final class InventoryFilters {
    public static final int COUNT = 6, MAX_QUERY = CataloguePage.MAX_QUERY;
    static final InventoryFilters RECIPES = new InventoryFilters(CataloguePage.search());
    private static final List<ItemStack> ICONS = CataloguePage.FILTERS.stream().map(f -> new ItemStack(f.icon())).toList();
    private static final ResourceLocation HOVER = ResourceLocation.fromNamespaceAndPath("exile_core", "dusk/slot_hover");
    private final ListSearch<Entry> lines;

    public InventoryFilters() { this(new CataloguePage.Lines()); }
    private InventoryFilters(ListSearch<Entry> lines) { this.lines = lines; }

    public String typed() { return lines.typed(); }
    public void edit(String text) { lines.edit(text); }
    public void clear() { lines.find(""); }
    public boolean active() { return lines.active(); }

    public Catalogue.Sift scan(List<Entry> stock, boolean marked) {
        Predicate<Entry> keep = lines.narrowing() ? lines.predicate(CataloguePage.FILTERS) : null;
        if (marked) {
            Predicate<Entry> saved = row -> Jotter.marked(row.thing);
            keep = keep == null ? saved : keep.and(saved);
        }
        return new Catalogue.Sift(stock, Query.of(typed()), keep);
    }

    public Component hint(int i) {
        var f = CataloguePage.FILTERS.get(i);
        return lines.selected(f) ? tr("sidebar.remove", f.name()) : f.name();
    }

    public Component toggle(int i) {
        var f = CataloguePage.FILTERS.get(i);
        lines.toggle(f);
        return tr(lines.selected(f) ? "sidebar.applied" : "sidebar.removed", f.name());
    }

    public void draw(GuiGraphics g, int i, int x, int y, int size, boolean hover) {
        boolean on = lines.selected(CataloguePage.FILTERS.get(i));
        if (on || hover) g.blitSprite(HOVER, x, y, size, size);
        g.pose().pushPose();
        g.pose().translate(x + 1, y + 1, 0);
        float scale = (size - 2) / 16f;
        g.pose().scale(scale, scale, 1);
        g.renderItem(ICONS.get(i), 0, 0);
        g.pose().popPose();
        if (on) {
            int gold = DuskArt.opaque(Dusk.GILT_HI);
            g.renderOutline(x, y, size, size, gold);
            g.fill(x + size / 4, y + size - 2, x + size - size / 4, y + size, gold);
        }
    }
}
