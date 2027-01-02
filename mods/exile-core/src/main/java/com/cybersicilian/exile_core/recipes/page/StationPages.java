package com.cybersicilian.exile_core.recipes.page;

import static com.cybersicilian.exile_core.recipes.page.Paper.*;

import com.cybersicilian.exile.rules.CraftGrid;
import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.RecipeRack;
import com.cybersicilian.exile_core.crafting.StationAssignments;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.ledger.client.LedgerRecipes;
import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.Things;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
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
 * inventory's unlocked grid) and the crafting stump. There is no crafting table in the pack, so vanilla's Crafting
 * category gives way to these: each recipe is drawn on the station's own surface, and a stump recipe that reaches into
 * the outer ring says so, with what an inlaid cell costs.
 */
final class StationPages {
    private StationPages() {}

    private static final ResourceLocation INLAY = Paper.id("textures/block/crafting_stump_inlay.png");

    /**
     * A shaped or shapeless crafting recipe as a {@code side} x {@code side} list (row-major for shapes, input order for
     * shapeless recipes). The side is at least 3, or
     * the recipe's longer side (up to 6 for {@code exile_core:shaped}). Special recipes have no grid.
     */
    record Grid(List<Things> cells, int width, int height, boolean shapeless, Things output, int side, @Nullable RecipeHolder<CraftingRecipe> holder) {
        Grid(List<Things> cells, int width, int height, boolean shapeless, Things output) {
            this(cells, width, height, shapeless, output, 3, null);
        }

        int used() {
            int n = 0;
            for (Things i : cells) if (!i.isEmpty()) n++;
            return n;
        }

        // The hand grid grows from the top left. Finish each square before using the next ring.
        private static final int[] SHAPELESS_ORDER = {0, 1, 3, 4, 2, 5, 6, 7, 8};

        /** The same physical slot for the diagram and autofill, preserving ingredient order. */
        int slot(int i) { return shapeless && side == 3 ? SHAPELESS_ORDER[i] : i; }

        static int shapelessSide(int count) {
            return Math.max(3, (int) Math.ceil(Math.sqrt(count)));
        }

        int[] ownCells() {
            int[] out = new int[used()];
            int k = 0;
            for (int i = 0; i < cells.size(); i++) if (!cells.get(i).isEmpty()) out[k++] = slot(i);
            return out;
        }

        /** Cells of the outer ring (row or column 3) the recipe needs, set into the top-left corner. */
        int outerCells() {
            if (side > 3) return 0;
            int n = 0;
            for (int i = 0; i < cells.size(); i++) {
                int cell = slot(i);
                if (CraftGrid.ringOf(cell / side, cell % side) == 3 && !cells.get(i).isEmpty()) n++;
            }
            return n;
        }

        static Grid of(RecipeHolder<CraftingRecipe> holder, HolderLookup.Provider registries) {
            CraftingRecipe recipe = holder.value();
            ItemStack out = recipe.getResultItem(registries);
            if (out.isEmpty()) return null;
            List<Things> cells = new ArrayList<>();
            for (int i = 0; i < 9; i++) cells.add(Things.EMPTY);
            if (recipe instanceof ShapedRecipe shaped) {
                int w = shaped.getWidth(), h = shaped.getHeight();
                if (w > CraftGrid.MAX || h > CraftGrid.MAX) return null;
                int side = Math.max(3, Math.max(w, h));
                while (cells.size() < side * side) cells.add(Things.EMPTY);
                List<Ingredient> ings = shaped.getIngredients();
                for (int r = 0; r < h; r++) for (int c = 0; c < w; c++) cells.set(r * side + c, Things.of(ings.get(r * w + c)));
                return new Grid(cells, w, h, false, Things.of(out), side, holder);
            }
            if (recipe instanceof ShapelessRecipe) {
                List<Ingredient> ings = recipe.getIngredients();
                int side = shapelessSide(ings.size());
                if (side > CraftGrid.MAX) return null;
                while (cells.size() < side * side) cells.add(Things.EMPTY);
                for (int i = 0; i < ings.size(); i++) cells.set(i, Things.of(ings.get(i)));
                return new Grid(cells, side, side, true, Things.of(out), side, holder);
            }
            return null;
        }
    }

    /** A page your own grid (the inventory's 3x3) can make: where each input goes on it ({@link HandFill}). */
    interface OwnGrid {
        int[] ownCells();
    }

    /** The compact single-input pages are already filed under By Hand. Keep the original id for saved plans. */
    @Nullable
    static Page handDiagram(Leaf leaf, PageKind hand) {
        if (!(leaf instanceof OwnStump stump) || stump.hasHandPage() || stump.inputs().isEmpty()) return null;
        return new Hand(hand, stump.id(), stump.grid());
    }

    static final class Hand extends Page implements OwnGrid {
        private final Grid grid;
        private final int side;

        Hand(PageKind category, ResourceLocation id, Grid grid) {
            super(category, id, 92, 30);
            this.grid = grid;
            for (Things i : grid.cells()) if (!i.isEmpty()) inputs.add(i);
            outputs.add(grid.output());
            side = inputs.size() == 1 ? 1 : grid.outerCells() > 0 ? 3 : 2;
            width += (side - 1) * 18;
            height += (side - 1) * 18;
        }

        @Override
        public int[] ownCells() { return side == 1 ? new int[]{0} : grid.ownCells(); }

        @Override
        public boolean byHand() { return true; }

        @Override
        public Fill fill(AbstractContainerScreen<?> screen) { return HandFill.of(screen, ownCells(), inputs); }

        @Override
        protected void draw(PageSheet w) {
            int mid = height / 2;
            w.addDrawable(6, mid - 8, 16, 16, (g, mx, my, d) -> HAND_ICON.draw(g, 0, 0));
            w.addTooltipText(List.of(tr(side == 3 ? "fill.ring" : "hand.tip")), 6, mid - 8, 16, 16);
            if (side == 1) w.addSlot(inputs.getFirst(), 26, 6);
            else {
                for (int i = 0; i < grid.cells().size(); i++) {
                    int cell = grid.slot(i), col = cell % grid.side(), row = cell / grid.side();
                    if (row < side && col < side) w.addSlot(grid.cells().get(i), 26 + col * 18, 6 + row * 18);
                }
                if (grid.shapeless()) {
                    w.addTexture(Plate.SHAPELESS, width - 46, 4);
                    w.addTooltipText(List.of(tr("stump.shapeless")), width - 46, 4, 9, 8);
                }
            }
            w.addTexture(Plate.EMPTY_ARROW, width - 46, mid - 8);
            w.addSlot(grid.output(), width - 22, mid - 9);
        }
    }

    /**
     * A grid recipe on the general station under the crosshair, or its usual diagram elsewhere.
     * Only recipes available to the hand grid may fill it from the Ledger.
     */
    static class Stump extends Page {
        private final Grid grid;
        private final boolean byHandToo;
        private final Component inlay;
        @Nullable private StationKind lastKind;
        private long lastCells;
        private record Diagram(CraftGrid surface, List<Things> slots) {}
        @Nullable private Diagram diagram;
        @Nullable private PageSheet targeted;

        Stump(PageKind category, ResourceLocation id, Grid grid, boolean byHandToo, StationAssignments.Cost cost) {
            super(category, id, gridWidth(grid.side()), gridHeight(grid.side()));
            this.grid = grid;
            this.byHandToo = byHandToo;
            int n = grid.outerCells();
            this.inlay = n == 0 ? null : cost == null ? tr("stump.inlay", n)
                    : tr("stump.inlay_cost", n, cost.count(), Component.translatable(tagName(cost)));
            if (inlay != null) this.height += textHeight(inlay, 120) + 2;
            for (Things i : grid.cells()) if (!i.isEmpty()) inputs.add(i);
            outputs.add(grid.output());
        }

        /** Resolve once per station kind and usable cell mask. Equal masks can belong to different sized benches. */
        private int targetSide() {
            if (grid.holder() == null) return 0;
            var bench = LedgerRecipes.targetGrid();
            if (bench == null || grid.side() > bench.size() || bench.getLevel() == null) return 0;
            long bits = bench.usableCells();
            if (bench.kind() != lastKind || bits != lastCells) {
                lastKind = bench.kind();
                lastCells = bits;
                targeted = null;
                diagram = null;
                if (inputs.size() <= Long.bitCount(bits) && StationAssignments.INSTANCE.allows(
                        bench.station(), grid.holder(), bench.getLevel().registryAccess())) {
                    CraftGrid active = new CraftGrid(bench.size(), bits);
                    List<int[]> placement = RecipeRack.layout(grid.holder().value(), active);
                    if (placement != null && placement.size() == inputs.size()) {
                        diagram = new Diagram(active, RecipeRack.diagram(bench.size(), placement, inputs, Things.EMPTY));
                    }
                }
            }
            return diagram == null ? 0 : diagram.surface().ringCap();
        }

        private static int gridWidth(int side) { return side * 18 + 74; }
        private static int gridHeight(int side) { return side * 18 + 10; }

        @Override
        public int width() {
            int side = targetSide();
            return side == 0 ? super.width() : gridWidth(side);
        }

        @Override
        public int height() {
            int side = targetSide();
            return side == 0 ? super.height() : gridHeight(side);
        }

        @Override
        protected PageSheet sheet() {
            int side = targetSide();
            if (side == 0) return super.sheet();
            if (targeted == null) {
                targeted = new PageSheet(gridWidth(side), gridHeight(side));
                drawGrid(targeted, diagram);
            }
            return targeted;
        }

        @Override
        protected void draw(PageSheet w) { drawGrid(w, null); }

        private void drawGrid(PageSheet w, @Nullable Diagram layout) {
            CraftGrid surface = layout == null ? null : layout.surface();
            int side = surface == null ? grid.side() : surface.ringCap();
            int span = side * 18, x = span + 10;
            if (side > 3) benchTop(w, side);
            else stumpTop(w, surface != null ? surface : grid.outerCells() > 0 ? CraftGrid.square(3) : null);
            for (int i = 0; i < side * side; i++) {
                int cell = layout == null ? grid.slot(i) : i;
                int row = cell / side, col = cell % side;
                // Locked cells stay bare wood, exactly as on the bench.
                if (surface != null && !surface.owns(row, col)) continue;
                Things input = layout == null ? grid.cells().get(i) : layout.slots().get(i);
                w.addSlot(input, 6 + col * 18, 6 + row * 18).drawBack(side > 3);
            }
            if (grid.shapeless()) {
                w.addTexture(Plate.SHAPELESS, x + 2, 4);
                w.addTooltipText(List.of(tr("stump.shapeless")), x + 2, 4, 9, 8);
            }
            int mid = 6 + span / 2;
            w.addTexture(Plate.EMPTY_ARROW, x + 4, mid - 8);
            w.addSlot(grid.output(), x + 32, mid - 13).large(true);
            if (byHandToo) {
                w.addDrawable(x + 46, 4, 16, 16, (g, mx, my, d) -> HAND_ICON.draw(g, 0, 0));
                w.addTooltipText(List.of(tr("stump.by_hand_too")), x + 46, 4, 16, 16);
            }
            if (layout == null && inlay != null) inkWrapped(w, inlay, 4, span + 10, 120, RED_INK);
        }

        Grid grid() { return grid; }
        boolean hasHandPage() { return byHandToo; }

        static String tagName(StationAssignments.Cost cost) {
            ResourceLocation t = cost.tag().location();
            return "tag.item." + t.getNamespace() + "." + t.getPath().replace('/', '.');
        }
    }

    /** A fixed parts tray. Group identical alternatives in reading order, as the rack does. */
    static final class Tray extends Page {
        private final int columns;
        private final int places;
        private final Component instruction;

        Tray(PageKind category, ResourceLocation id, Grid grid, int columns, int places, Component instruction) {
            super(category, id, 128, 0);
            this.columns = columns;
            this.places = places;
            this.instruction = instruction;
            var stacks = new java.util.LinkedHashMap<List<String>, Things>();
            for (Things unit : grid.cells()) {
                if (unit.isEmpty()) continue;
                var keys = unit.options().stream().map(t -> t.key()).sorted().toList();
                stacks.merge(keys, unit, (stack, next) -> {
                    long count = stack.amount() + next.amount();
                    return new Things(stack.options().stream().map(t -> t.times(count)).toList(), count);
                });
            }
            inputs.addAll(stacks.values());
            outputs.add(grid.output());
            height = 12 + rows() * 18 + textHeight(instruction, 120);
        }

        private int rows() { return (Math.max(places, inputs.size()) + columns - 1) / columns; }

        @Override
        protected void draw(PageSheet w) {
            int span = columns * 18, mid = 6 + rows() * 9;
            w.addDrawable(4, 4, span + 4, rows() * 18 + 4, (g, mx, my, d) -> {
                g.fill(0, 0, span + 4, rows() * 18 + 4, 0xFF30282A);
                for (int i = 0; i < places; i++) frame(g, 2 + i % columns * 18, 2 + i / columns * 18, 18, 18, BRASS);
            });
            for (int i = 0; i < inputs.size(); i++)
                w.addSlot(inputs.get(i), 6 + i % columns * 18, 6 + i / columns * 18);
            w.addTexture(Plate.EMPTY_ARROW, span + 14, mid - 8);
            w.addSlot(outputs.get(0), span + 42, mid - 13).large(true);
            inkWrapped(w, instruction, 4, rows() * 18 + 10, 120, RED_INK);
        }
    }

    /** A bigger station's work surface behind its {@code side} x {@code side} grid: dark wood, slot wells on it. */
    private static void benchTop(PageSheet w, int side) {
        int s = side * 18 + 4;
        w.addDrawable(4, 4, s, s, (g, mx, my, d) -> g.fill(0, 0, s, s, 0xFF3A2414));
    }

    /** The stump's top at (4, 4), a little wider than its 3x3, with only the available outer cells edged in brass. */
    private static void stumpTop(PageSheet w, @Nullable CraftGrid surface) {
        Block top = CraftingRegistry.STUMPS.containsKey("oak") ? CraftingRegistry.STUMPS.get("oak").get() : null;
        w.addDrawable(4, 4, 58, 58, (g, mx, my, d) -> {
            g.fill(0, 0, 58, 58, 0xFF3A2414);
            if (top != null) drawBlockTop(g, top, 1, 1, 56, 56);
            if (surface == null) return;
            // the outer ring inlaid, as the stump shows it, edged in brass so it reads at a glance
            for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) {
                if ((r != 2 && c != 2) || !surface.owns(r, c)) continue;
                g.blit(INLAY, 2 + c * 18, 2 + r * 18, 0, 0, 18, 18, 18, 18);
                frame(g, 2 + c * 18, 2 + r * 18, 18, 18, BRASS);
            }
        });
    }

    /**
     * Inlaying the stump's outer ring as its own page (#253): sneak-use a bare cell beside an inlaid one and pay the
     * ring's coins ({@code exile/stations}, the stump's {@code cell_costs}); the new cell then takes ingredients.
     */
    static final class Inlay extends Page {
        private static final int RING = 3;
        private final Things coins;
        private final Things stump;
        private final Component how;

        Inlay(PageKind category, Things stump, @Nullable StationAssignments.Cost cost) {
            super(category, Paper.id("/crafting_stump/inlay"), 128, 64);
            this.stump = stump;
            this.coins = cost == null ? Things.EMPTY : Things.of(cost.tag(), cost.count());
            int cells = CraftGrid.cellsInRing(RING);
            this.how = cost == null ? tr("stump.inlay_free", cells)
                    : tr("stump.inlay_how", cells, cost.count(), Component.translatable(Stump.tagName(cost)));
            if (cost != null) inputs.add(coins);
            catalysts.add(stump);
            this.height = 64 + textHeight(how, 120) + 2;
        }

        @Override
        public boolean plans() { return false; }

        @Override
        protected void draw(PageSheet w) {
            stumpTop(w, CraftGrid.square(3));
            if (!coins.isEmpty()) w.addSlot(coins, 72, 8).appendTooltip(tr("stump.inlay_pay"));
            w.addTexture(Plate.EMPTY_ARROW, 70, 30);
            w.addSlot(stump, 98, 28).catalyst(true);
            inkWrapped(w, how, 4, 64, 120, INK);
        }
    }

    /** A stump page whose recipe your own grid may make too. */
    static final class OwnStump extends Stump implements OwnGrid {
        OwnStump(PageKind category, ResourceLocation id, Grid grid, boolean byHandToo, StationAssignments.Cost cost) {
            super(category, id, grid, byHandToo, cost);
        }

        @Override
        public int[] ownCells() { return grid().ownCells(); }

        @Override
        public Fill fill(AbstractContainerScreen<?> screen) { return HandFill.of(screen, ownCells(), inputs); }
    }
}
