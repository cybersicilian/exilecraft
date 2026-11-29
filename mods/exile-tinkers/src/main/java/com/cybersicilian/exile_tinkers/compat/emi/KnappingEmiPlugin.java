package com.cybersicilian.exile_tinkers.compat.emi;

import static com.cybersicilian.exile_core.compat.emi.ExileEmi.*;

import com.cybersicilian.exile.rules.knapping.KnapGrid;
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
        List<EmiIngredient> hammers = new ArrayList<>();
        for (KnapTable.Stone stone : KnapTable.stones()) {
            EmiIngredient items = stoneItems(stone);
            if (items.isEmpty()) continue;
            hammers.add(items);
            if (!stone.knappable()) continue;
            registry.addWorkstation(KNAPPING, items);
            for (KnapTable.Pattern p : KnapTable.patterns()) {
                if (!p.accepts(stone.material())) continue;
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

    /** One head from one stone: the pattern drawn on the stone, the hammerstone, the head. */
    static final class Knap extends Page {
        private static final int CELL = 5, GRID = 8 * CELL;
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
            w.addDrawable(4, 4, GRID, GRID, (g, mx, my, d) -> {
                g.fill(0, 0, GRID, GRID, PAPER_SHADE);
                for (int y = 0; y < KnapGrid.SIZE; y++) for (int x = 0; x < KnapGrid.SIZE; x++) {
                    if (KnapGrid.has(mask, x, y)) {
                        drawBlock(g, display, x * CELL, y * CELL, CELL, CELL);
                    } else {
                        // a struck chip: the faint print it leaves on the ground
                        g.fill(x * CELL + 1, y * CELL + 1, x * CELL + CELL - 1, y * CELL + CELL - 1, 0x208C785A);
                    }
                }
            });
            w.addTooltipText(List.of(tr("knapping.grid")), 4, 4, GRID, GRID);
            int x = GRID + 10;
            w.addSlot(input, x, 4).appendTooltip(tr("knapping.lay"));
            if (!hammer.isEmpty()) w.addSlot(hammer, x + 20, 4).catalyst(true).appendTooltip(tr("knapping.hammer"));
            w.addTexture(EmiTexture.EMPTY_ARROW, x, 26);
            w.addSlot(output, x + 28, 25).recipeContext(this);
        }
    }

}
