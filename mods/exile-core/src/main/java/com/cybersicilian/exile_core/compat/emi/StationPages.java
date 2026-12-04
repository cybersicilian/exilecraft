package com.cybersicilian.exile_core.compat.emi;

import static com.cybersicilian.exile_core.compat.emi.ExileEmi.*;

import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.StationAssignments;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.block.Block;

/**
 * The crafting grid's recipes, sorted by the station that makes them ({@code exile/stations}): your own hands (the
 * inventory's one cell) and the crafting stump. There is no crafting table in the pack, so EMI's vanilla Crafting
 * category gives way to these: each recipe is drawn on the station's own surface, and a stump recipe that reaches into
 * the outer ring says so, with what an inlaid cell costs.
 */
final class StationPages {
    private StationPages() {}

    private static final ResourceLocation INLAY = id("textures/block/crafting_stump_inlay.png");

    /** A shaped or shapeless crafting recipe as a 3x3 list (row-major) plus its shape; null for special recipes. */
    record Grid(List<EmiIngredient> cells, int width, int height, boolean shapeless, EmiStack output) {
        int used() {
            int n = 0;
            for (EmiIngredient i : cells) if (!i.isEmpty()) n++;
            return n;
        }

        /** Cells of the outer ring (row or column 3) the recipe needs, set into the top-left corner. */
        int outerCells() {
            if (shapeless) return Math.max(0, used() - 4);
            int n = 0;
            for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) {
                if ((r == 2 || c == 2) && !cells.get(r * 3 + c).isEmpty()) n++;
            }
            return n;
        }

        static Grid of(RecipeHolder<CraftingRecipe> holder, HolderLookup.Provider registries) {
            CraftingRecipe recipe = holder.value();
            ItemStack out = recipe.getResultItem(registries);
            if (out.isEmpty()) return null;
            List<EmiIngredient> cells = new ArrayList<>();
            for (int i = 0; i < 9; i++) cells.add(EmiStack.EMPTY);
            if (recipe instanceof ShapedRecipe shaped) {
                int w = shaped.getWidth(), h = shaped.getHeight();
                if (w > 3 || h > 3) return null;
                List<Ingredient> ings = shaped.getIngredients();
                for (int r = 0; r < h; r++) for (int c = 0; c < w; c++) cells.set(r * 3 + c, EmiIngredient.of(ings.get(r * w + c)));
                return new Grid(cells, w, h, false, EmiStack.of(out));
            }
            if (recipe instanceof ShapelessRecipe) {
                List<Ingredient> ings = recipe.getIngredients();
                if (ings.size() > 9) return null;
                for (int i = 0; i < ings.size(); i++) cells.set(i, EmiIngredient.of(ings.get(i)));
                return new Grid(cells, 3, 3, true, EmiStack.of(out));
            }
            return null;
        }
    }

    /** Your own grid: one cell, one ingredient. */
    static final class Hand extends Page {
        private final EmiIngredient input;
        private final EmiStack output;

        Hand(EmiRecipeCategory category, ResourceLocation id, Grid grid) {
            super(category, id, 92, 30);
            EmiIngredient in = EmiStack.EMPTY;
            for (EmiIngredient i : grid.cells()) if (!i.isEmpty()) { in = i; break; }
            this.input = in;
            this.output = grid.output();
            inputs.add(input);
            outputs.add(output);
        }

        @Override
        protected void draw(WidgetHolder w) {
            w.addDrawable(6, 7, 16, 16, (g, mx, my, d) -> HAND_ICON.render(g, 0, 0, d));
            w.addTooltipText(List.of(tr("hand.tip")), 6, 7, 16, 16);
            w.addSlot(input, 26, 6);
            w.addTexture(EmiTexture.EMPTY_ARROW, 46, 7);
            w.addSlot(output, 70, 6).recipeContext(this);
        }
    }

    /** The crafting stump: the 3x3 on the stump's top; ring 3 cells drawn inlaid when the recipe needs them. */
    static final class Stump extends Page {
        private final Grid grid;
        private final boolean byHandToo;
        private final StationAssignments.Cost cost;
        private final Component inlay;

        Stump(EmiRecipeCategory category, ResourceLocation id, Grid grid, boolean byHandToo, StationAssignments.Cost cost) {
            super(category, id, 128, 64);
            this.grid = grid;
            this.byHandToo = byHandToo;
            this.cost = cost;
            int n = grid.outerCells();
            this.inlay = n == 0 ? null : cost == null ? tr("stump.inlay", n)
                    : tr("stump.inlay_cost", n, cost.count(), Component.translatable(tagName(cost)));
            if (inlay != null) this.height = 64 + textHeight(inlay, 120) + 2;
            for (EmiIngredient i : grid.cells()) if (!i.isEmpty()) inputs.add(i);
            outputs.add(grid.output());
        }

        @Override
        protected void draw(WidgetHolder w) {
            Block top = CraftingRegistry.STUMPS.containsKey("oak") ? CraftingRegistry.STUMPS.get("oak").get() : null;
            boolean outer = grid.outerCells() > 0;
            // the stump's top, a little wider than the grid, with the inlaid ring where the recipe reaches it
            w.addDrawable(4, 4, 58, 58, (g, mx, my, d) -> {
                g.fill(0, 0, 58, 58, 0xFF3A2414);
                if (top != null) drawBlockTop(g, top, 1, 1, 56, 56);
                if (outer) {
                    // the outer ring inlaid, as the stump shows it, edged in brass so it reads at a glance
                    for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) {
                        if (r != 2 && c != 2) continue;
                        g.blit(INLAY, 2 + c * 18, 2 + r * 18, 0, 0, 18, 18, 18, 18);
                        frame(g, 2 + c * 18, 2 + r * 18, 18, 18, BRASS);
                    }
                }
            });
            for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) {
                w.addSlot(grid.cells().get(r * 3 + c), 6 + c * 18, 6 + r * 18).drawBack(false);
            }
            if (grid.shapeless()) {
                w.addTexture(EmiTexture.SHAPELESS, 66, 4);
                w.addTooltipText(List.of(tr("stump.shapeless")), 66, 4, 9, 8);
            }
            w.addTexture(EmiTexture.EMPTY_ARROW, 68, 24);
            w.addSlot(grid.output(), 96, 19).large(true).recipeContext(this);
            if (byHandToo) {
                w.addDrawable(110, 4, 16, 16, (g, mx, my, d) -> HAND_ICON.render(g, 0, 0, d));
                w.addTooltipText(List.of(tr("stump.by_hand_too")), 110, 4, 16, 16);
            }
            if (inlay != null) inkWrapped(w, inlay, 4, 64, 120, RED_INK);
        }

        private static String tagName(StationAssignments.Cost cost) {
            ResourceLocation t = cost.tag().location();
            return "tag.item." + t.getNamespace() + "." + t.getPath().replace('/', '.');
        }
    }
}
