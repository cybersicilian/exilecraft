package com.cybersicilian.exile_tinkers.recipes;

import static com.cybersicilian.exile_core.recipes.page.Paper.*;

import com.cybersicilian.exile.rules.knapping.CarveGrid;
import com.cybersicilian.exile.rules.knapping.KnapGrid;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.Things;
import com.cybersicilian.exile_core.recipes.page.GuidePages;
import com.cybersicilian.exile_core.recipes.page.Page;
import com.cybersicilian.exile_core.recipes.page.PageSheet;
import com.cybersicilian.exile_core.recipes.page.Plate;
import com.cybersicilian.exile_core.recipes.page.WorldPage;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.Act0;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import com.cybersicilian.exile_tinkers.act0.knapping.KnapTable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

/**
 * Knapping in the Ledger (By hand tab: the first tools): one page per head pattern and hard stone, the 8x8 drawn in the
 * stone's own texture with the chips you strike off left bare, as Exile Core's other By hand pages are drawn. A soft
 * stone gets no pages; it crumbles. Stripping a log for a bark strip is a world interaction.
 */
public final class KnappingPages {
    public static final PageKind KNAPPING = PageKind.of(ExileTinkers.id("knapping"), Things.of(Items.FLINT));

    private KnappingPages() {}

    public static void write(RecipeBook.Writer registry) {
        GuidePages.register(registry, List.of(KNAPPING));   // how to lay a stone and strike it, before the patterns
        List<Things> hammers = new ArrayList<>();
        for (KnapTable.Stone stone : KnapTable.stones()) {
            Things items = stoneItems(stone);
            if (items.isEmpty()) continue;
            if (!stone.medium().carved() && !stone.fromItem()) {   // sticks, bones and gems are cut, not struck with
                hammers.add(items);
                registry.page(new Wear(stone, items));
            }
            if (!stone.knappable()) continue;
            registry.maker(KNAPPING, items);
            for (Map.Entry<String, Things> stock : byMaterial(stone, items).entrySet()) {
                String material = stock.getKey();
                for (KnapTable.Pattern p : KnapTable.patterns()) {
                    if (!p.accepts(material, stone.medium())) continue;
                    ItemStack head = TinkersParts.part(p.result(), material);
                    if (head.isEmpty()) continue;
                    registry.page(new Knap(stone, p, stock.getValue(), Things.of(head), stone.fromItem() ? material : ""));
                }
            }
        }
        Things hammer = hammers.isEmpty() ? Things.EMPTY : Things.any(hammers);
        Knap.hammer = hammer;

        registry.page(WorldPage.builder()
                .id(ExileTinkers.id("/world/bark_strip"))
                .leftInput(Things.of(ItemTags.LOGS))
                .rightInput(Things.of(ItemTags.AXES), true)
                .output(Things.of(Act0.BARK_STRIP.get()))
                .build());
    }

    /**
     * A row's stock by the Tinkers material it is made of: the whole row as one, or, for a row whose items bring their
     * own material ({@link KnapTable.Stone#fromItem}), each material with its items (crimson planks apart from oak).
     */
    private static Map<String, Things> byMaterial(KnapTable.Stone stone, Things items) {
        Map<String, Things> out = new LinkedHashMap<>();
        if (!stone.fromItem()) {
            out.put(stone.material(), items);
            return out;
        }
        Map<String, List<Things>> grouped = new LinkedHashMap<>();
        Set<Item> seen = new LinkedHashSet<>(stone.items());
        if (stone.tag() != null) {
            BuiltInRegistries.ITEM.getTagOrEmpty(stone.tag()).forEach(h -> seen.add(h.value()));
        }
        for (Item item : seen) {
            String material = KnapTable.materialOf(stone, new ItemStack(item));
            if (!material.isEmpty()) grouped.computeIfAbsent(material, m -> new ArrayList<>()).add(Things.of(item));
        }
        grouped.forEach((m, things) -> out.put(m, things.size() == 1 ? things.get(0) : Things.any(things)));
        return out;
    }

    private static Things stoneItems(KnapTable.Stone stone) {
        List<Things> parts = new ArrayList<>();
        for (Item i : stone.items()) parts.add(Things.of(i));
        if (stone.tag() != null) parts.add(Things.of(stone.tag()));
        parts.removeIf(Things::isEmpty);
        return parts.isEmpty() ? Things.EMPTY : parts.size() == 1 ? parts.get(0) : Things.any(parts);
    }

    /**
     * A stone as a hammerstone (#253): how many strikes it lasts ({@code hammer_uses} on its knapping stone row,
     * {@link com.cybersicilian.exile_tinkers.act0.knapping.HammerWear}) before it shatters, drawn as a wear bar
     * scaled against the hardiest stone's.
     */
    static final class Wear extends Page {
        private static final int BAR = 40;
        private final Things stone;
        private final int uses;
        private final net.minecraft.network.chat.Component how;

        Wear(KnapTable.Stone row, Things stone) {
            super(KNAPPING, ExileTinkers.id("/hammerstone/" + row.id().getPath().replace("stones/", "")), 118, 30);
            this.stone = stone;
            this.uses = row.hammerUses();
            this.how = tr("knapping.wear", uses);
            catalysts.add(stone);
            this.height = Math.max(30, 4 + textHeight(how, 118 - 26) + 2);
        }

        @Override
        public boolean plans() { return false; }

        @Override
        protected void draw(PageSheet w) {
            int most = KnapTable.stones().stream().mapToInt(KnapTable.Stone::hammerUses).max().orElse(uses);
            w.addSlot(stone, 4, 4).catalyst(true);
            w.addDrawable(4, 24, BAR, 3, (g, mx, my, d) -> {
                g.fill(0, 0, BAR, 3, PAPER_SHADE);
                g.fill(0, 0, Math.max(1, BAR * uses / Math.max(1, most)), 3, INK);
            });
            inkWrapped(w, how, 24, 4, 118 - 26, FADED);
        }
    }

    /** One head from one stone: the pattern drawn on the stone, the hammerstone, the head. */
    static final class Knap extends Page {
        private static final int CELL = 5, GRID = 8 * CELL, PIXEL = 2;
        static Things hammer = Things.EMPTY;

        private final KnapTable.Stone stone;
        private final KnapTable.Pattern pattern;
        private final Things input;
        private final Things output;

        /** @param material the stock's own material when the row reads it from each item, else empty (one page). */
        Knap(KnapTable.Stone stone, KnapTable.Pattern pattern, Things input, Things output, String material) {
            super(KNAPPING, ExileTinkers.id("/knapping/" + pattern.id().getPath() + "/" + stone.id().getPath().replace("stones/", "")
                    + (material.isEmpty() ? "" : "/" + material.replace(':', '_').replace('#', '_'))), 118, GRID + 8);
            this.stone = stone;
            this.pattern = pattern;
            this.input = input;
            this.output = output;
            inputs.add(input);
            outputs.add(output);
        }

        @Override
        protected void draw(PageSheet w) {
            Block display = stone.display();
            long mask = pattern.mask();
            PixelMask pixels = pattern.pixels();
            PixelMask blank = pixels.grow(CarveGrid.MARGIN);
            boolean carved = pattern.carved();
            w.addDrawable(4, 4, GRID, GRID, (g, mx, my, d) -> {
                g.fill(0, 0, GRID, GRID, PAPER_SHADE);
                if (carved) {
                    // the part's own sprite, pixel for pixel, in the blank it is cut from
                    int c = PIXEL;
                    int o = (GRID - PixelMask.SIZE * c) / 2;
                    for (int y = 0; y < PixelMask.SIZE; y++) for (int x = 0; x < PixelMask.SIZE; x++) {
                        if (pixels.has(x, y)) {
                            drawBlock(g, display, o + x * c, o + y * c, c, c);
                        } else if (blank.has(x, y)) {
                            g.fill(o + x * c, o + y * c, o + x * c + c, o + y * c + c, 0x408C785A);
                        }
                    }
                    return;
                }
                for (int y = 0; y < KnapGrid.SIZE; y++) for (int x = 0; x < KnapGrid.SIZE; x++) {
                    if (KnapGrid.has(mask, x, y)) {
                        drawBlock(g, display, x * CELL, y * CELL, CELL, CELL);
                    } else {
                        // a struck chip: the faint print it leaves on the ground
                        g.fill(x * CELL + 1, y * CELL + 1, x * CELL + CELL - 1, y * CELL + CELL - 1, 0x208C785A);
                    }
                }
            });
            w.addTooltipText(List.of(tr(carved ? "knapping.carve" : "knapping.grid")), 4, 4, GRID, GRID);
            int x = GRID + 10;
            w.addSlot(input, x, 4).appendTooltip(tr("knapping.lay"));
            if (stone.medium().carved()) {
                w.addSlot(Things.of(Act0.CARVING_KNIVES), x + 20, 4).catalyst(true).appendTooltip(tr("knapping.knife"));
            } else if (!hammer.isEmpty()) {
                w.addSlot(hammer, x + 20, 4).catalyst(true).appendTooltip(tr("knapping.hammer"));
            }
            w.addTexture(Plate.EMPTY_ARROW, x, 26);
            w.addSlot(output, x + 28, 25);
        }
    }

}
