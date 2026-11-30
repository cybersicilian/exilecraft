package com.cybersicilian.exile_tinkers.compat.emi;

import static com.cybersicilian.exile_core.compat.emi.ExileEmi.*;

import com.cybersicilian.exile.rules.knapping.CarveGrid;
import com.cybersicilian.exile.rules.knapping.KnapGrid;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_core.compat.emi.GuidePages;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.Act0;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import com.cybersicilian.exile_tinkers.act0.knapping.KnapTable;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.recipe.EmiWorldInteractionRecipe;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

/**
 * Knapping in EMI (By hand tab: the first tools): one page per head pattern and hard stone, the 8x8 drawn in the
 * stone's own texture with the chips you strike off left bare, as Exile Core's other By hand pages are drawn. A soft
 * stone gets no pages; it crumbles. Stripping a log for a bark strip is a world interaction.
 */
@EmiEntrypoint
public final class KnappingEmiPlugin implements EmiPlugin {
    public static final EmiRecipeCategory KNAPPING = category(ExileTinkers.id("knapping"), EmiStack.of(Items.FLINT));

    @Override
    public void register(EmiRegistry registry) {
        registry.addCategory(KNAPPING);
        GuidePages.register(registry, List.of(KNAPPING));   // how to lay a stone and strike it, before the patterns
        List<EmiIngredient> hammers = new ArrayList<>();
        for (KnapTable.Stone stone : KnapTable.stones()) {
            EmiIngredient items = stoneItems(stone);
            if (items.isEmpty()) continue;
            if (!stone.medium().carved()) {   // sticks and bones are cut, not struck with
                hammers.add(items);
                registry.addRecipe(new Wear(stone, items));
            }
            if (!stone.knappable()) continue;
            registry.addWorkstation(KNAPPING, items);
            for (KnapTable.Pattern p : KnapTable.patterns()) {
                if (!p.accepts(stone)) continue;
                ItemStack head = TinkersParts.part(p.result(), stone.material());
                if (head.isEmpty()) continue;
                registry.addRecipe(new Knap(stone, p, items, EmiStack.of(head)));
            }
        }
        EmiIngredient hammer = hammers.isEmpty() ? EmiStack.EMPTY : EmiIngredient.of(hammers);
        Knap.hammer = hammer;

        registry.addRecipe(EmiWorldInteractionRecipe.builder()
                .id(ExileTinkers.id("/world/bark_strip"))
                .leftInput(EmiIngredient.of(ItemTags.LOGS))
                .rightInput(EmiIngredient.of(ItemTags.AXES), true)
                .output(EmiStack.of(Act0.BARK_STRIP.get()))
                .build());
    }

    private static EmiIngredient stoneItems(KnapTable.Stone stone) {
        List<EmiIngredient> parts = new ArrayList<>();
        for (Item i : stone.items()) parts.add(EmiStack.of(i));
        if (stone.tag() != null) parts.add(EmiIngredient.of(stone.tag()));
        parts.removeIf(EmiIngredient::isEmpty);
        return parts.isEmpty() ? EmiStack.EMPTY : parts.size() == 1 ? parts.get(0) : EmiIngredient.of(parts);
    }

    /**
     * A stone as a hammerstone (#253): how many strikes it lasts ({@code hammer_uses} on its knapping stone row,
     * {@link com.cybersicilian.exile_tinkers.act0.knapping.HammerWear}) before it shatters, drawn as a wear bar
     * scaled against the hardiest stone's.
     */
    static final class Wear extends Page {
        private static final int BAR = 40;
        private final EmiIngredient stone;
        private final int uses;
        private final net.minecraft.network.chat.Component how;

        Wear(KnapTable.Stone row, EmiIngredient stone) {
            super(KNAPPING, ExileTinkers.id("/hammerstone/" + row.id().getPath().replace("stones/", "")), 118, 30);
            this.stone = stone;
            this.uses = row.hammerUses();
            this.how = tr("knapping.wear", uses);
            catalysts.add(stone);
            this.height = Math.max(30, 4 + textHeight(how, 118 - 26) + 2);
        }

        @Override
        public boolean supportsRecipeTree() { return false; }

        @Override
        protected void draw(WidgetHolder w) {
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
        static EmiIngredient hammer = EmiStack.EMPTY;

        private final KnapTable.Stone stone;
        private final KnapTable.Pattern pattern;
        private final EmiIngredient input;
        private final EmiStack output;

        Knap(KnapTable.Stone stone, KnapTable.Pattern pattern, EmiIngredient input, EmiStack output) {
            super(KNAPPING, ExileTinkers.id("/knapping/" + pattern.id().getPath() + "/" + stone.id().getPath().replace("stones/", "")),
                    118, GRID + 8);
            this.stone = stone;
            this.pattern = pattern;
            this.input = input;
            this.output = output;
            inputs.add(input);
            outputs.add(output);
        }

        @Override
        protected void draw(WidgetHolder w) {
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
                w.addSlot(EmiIngredient.of(Act0.CARVING_KNIVES), x + 20, 4).catalyst(true).appendTooltip(tr("knapping.knife"));
            } else if (!hammer.isEmpty()) {
                w.addSlot(hammer, x + 20, 4).catalyst(true).appendTooltip(tr("knapping.hammer"));
            }
            w.addTexture(EmiTexture.EMPTY_ARROW, x, 26);
            w.addSlot(output, x + 28, 25).recipeContext(this);
        }
    }

}
