package com.cybersicilian.exile_core.crafting;


import com.cybersicilian.exile_core.skills.Teaching;
import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.CraftGrid;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Handed;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.contamination.LandContamination;
import com.cybersicilian.exile_core.food.Cooking;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.GrownWhere;
import com.cybersicilian.exile_core.part.Turned;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.WorkCrates;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.worktop.Worktop;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.neoforged.neoforge.items.IItemHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A worker at a crafting station (docs/station-work.md, #693): the stump, workbench, prep table and the rest in
 * {@code exile/stations}. The lid sample of the station's out crate names what to make ({@link WorkCrates#order});
 * the station makes it only by a recipe its own assignment allows and its owned cells can hold, else it refuses
 * ({@link Step.Blocked}). The worker lays the ingredients one at a time on the cells the rack would use
 * ({@link RecipeRack#layout}), so a short supply shows exactly what is missing; one stroke is one craft. What it makes
 * lies on the station ({@link #MADE}) until it is taken into the out crate. A recipe gated by a skill
 * ({@link RecipeSkills}) needs the worker at that level, as it needs a player.
 */
final class StumpWork {
    /** The worktop slot a worker's finished craft lies in. */
    static final String MADE = "made";
    private static final Vector3f MADE_AT = new Vector3f(0.3F, 0F, 0.3F);

    private static final RackIndex<Item, RecipeHolder<CraftingRecipe>> ORDERS = new RackIndex<>();

    static void clearOrders() { ORDERS.clear(); }

    /** Only exact vanilla recipes have a fixed result here. Keep custom recipes in their original
     * positions and check the actual output, grid, ownership and supplies at each worker step. */
    private static List<RecipeHolder<CraftingRecipe>> orders(ServerLevel level, Item wanted) {
        var manager = level.getRecipeManager();
        return ORDERS.get(manager.getRecipes(), wanted, () -> manager.getAllRecipesFor(RecipeType.CRAFTING)
                .stream().filter(h -> {
                    var type = h.value().getClass();
                    return (type != ShapedRecipe.class && type != ShapelessRecipe.class)
                            || h.value().getResultItem(level.registryAccess()).is(wanted);
                }).toList());
    }

    private final CraftingStumpBlockEntity stump;

    StumpWork(CraftingStumpBlockEntity stump) {
        this.stump = stump;
    }

    @Nullable
    private ServerLevel level() {
        return stump.getLevel() instanceof ServerLevel sl ? sl : null;
    }

    private BlockPos pos() {
        return stump.getBlockPos();
    }

    /**
     * The recipe the out crate's sample asks for that this station may make on its cells: one the in crate and grid
     * can supply first (sticks from planks, not bamboo, when planks are stocked; #1091), then the station's own.
     */
    Optional<RecipeHolder<CraftingRecipe>> target(ServerLevel level) { return target(level, ItemStack.EMPTY); }

    /** As {@link #target(ServerLevel)}, counting {@code held} (what the worker took out of the crate) as supply. */
    private Optional<RecipeHolder<CraftingRecipe>> target(ServerLevel level, ItemStack held) {
        ItemStack want = WorkCrates.order(level, pos());
        if (want.isEmpty()) return Optional.empty();
        RecipeHolder<CraftingRecipe> best = null;
        int bestRank = -1;
        for (RecipeHolder<CraftingRecipe> h : orders(level, want.getItem())) {
            if (!ItemStack.isSameItem(h.value().getResultItem(level.registryAccess()), want)) continue;
            if (!StationAssignments.INSTANCE.allows(stump.station(), h, level.registryAccess())) continue;
            if (RecipeRack.layout(h.value(), stump) == null) continue;
            int rank = (supplied(level, h.value(), held) ? 2 : 0)
                    + (StationAssignments.INSTANCE.owns(stump.station(), h, level.registryAccess()) ? 1 : 0);
            if (rank > bestRank) {
                best = h;
                bestRank = rank;
                if (rank == 3) break;
            }
        }
        return Optional.ofNullable(best);
    }

    /** Whether each of the recipe's ingredients is held, on the grid or in the in crate. */
    private boolean supplied(ServerLevel level, CraftingRecipe recipe, ItemStack held) {
        IItemHandler in = WorkCrates.supply(level, pos());
        for (Ingredient ing : RecipeRack.ingredients(recipe)) {
            boolean found = ing.test(held);
            for (int i = 0; i < in.getSlots() && !found; i++) found = ing.test(in.getStackInSlot(i));
            for (int r = 0; r < stump.size() && !found; r++) for (int c = 0; c < stump.size() && !found; c++) found = ing.test(stump.item(r, c));
            if (!found) return false;
        }
        return true;
    }

    /**
     * The grid's cells once a town has readied the station for {@code order} (#2800): the fewest cells inlaid so a recipe
     * making it that this station may make fits, one whose every ingredient {@code from} (the in crate's sample) is
     * preferred. A shaped recipe gets its w x h rectangle at the grid's corner (bread's row of three on the starting 2x2
     * is one cell more), a shapeless one cells nearest the corner until each ingredient has one. Nothing past the
     * station's cap is inlaid, and a grid the recipe already fits is left as it is.
     */
    long inlaidFor(ServerLevel level, ItemStack order, ItemStack from) {
        CraftGrid g = stump.grid();
        if (order.isEmpty() || stump.kind().tray()) return g.bits();
        CraftingRecipe best = null;
        int bestRank = -1;
        for (RecipeHolder<CraftingRecipe> h : orders(level, order.getItem())) {
            if (!ItemStack.isSameItem(h.value().getResultItem(level.registryAccess()), order)) continue;
            if (!StationAssignments.INSTANCE.allows(stump.station(), h, level.registryAccess())) continue;
            boolean fromSample = !from.isEmpty() && RecipeRack.ingredients(h.value()).stream().allMatch(i -> i.test(from));
            int rank = (fromSample ? 2 : 0) + (StationAssignments.INSTANCE.owns(stump.station(), h, level.registryAccess()) ? 1 : 0);
            if (rank > bestRank) {
                best = h.value();
                bestRank = rank;
            }
        }
        if (best == null || RecipeRack.layout(best, stump) != null) return g.bits();
        if (best instanceof ShapedRecipe shaped) {
            // row by row from the corner: each new cell touches one owned before it
            for (int r = 0; r < shaped.getHeight(); r++) for (int c = 0; c < shaped.getWidth(); c++) g.buy(r, c);
        } else {
            int n = RecipeRack.ingredients(best).size();
            while (g.size() < n) {
                List<int[]> next = g.buyable();
                if (next.isEmpty()) break;
                int[] cell = next.stream().min(java.util.Comparator.comparingInt((int[] p) -> CraftGrid.ringOf(p[0], p[1]))).orElseThrow();
                g.buy(cell[0], cell[1]);
            }
        }
        return g.bits();
    }

    Step next() {
        ServerLevel level = level();
        if (level == null) return new Step.Blocked(List.of());
        ItemStack made = Worktop.get(level, pos(), MADE);
        if (!made.isEmpty()) return new Step.Take(made);
        Optional<RecipeHolder<CraftingRecipe>> target = target(level);
        if (target.isEmpty()) return new Step.Blocked(List.of(pos()));   // no order, or one this station doesn't make
        Lay set = new Lay(target.get().value());
        if (!set.fits()) return new Step.Blocked(List.of(pos()));         // something else lies on the grid
        List<Integer> missing = set.missing();
        if (missing.isEmpty()) return Step.Stroke.bareHanded();
        List<ItemStack> ghosts = new ArrayList<>();
        List<Step.Need> batch = new ArrayList<>();   // each cell's ingredient on its own, for the hauler (#2809)
        for (int k : missing) {
            ItemStack[] any = set.ings.get(k).getItems();
            ItemStack ghost = any.length > 0 ? any[0].copyWithCount(1) : ItemStack.EMPTY;
            if (!ghost.isEmpty()) ghosts.add(ghost);
            batch.add(new Step.Need(set.takes(k), ghost, 1));
        }
        return new Step.Load("ingredient", s -> set.cellFor(s) >= 0, ghosts, Optional.empty(), batch);
    }

    /** Lays one of {@code held} on the cell its ingredient goes on. */
    boolean offer(Worker who, ItemStack held) {
        ServerLevel level = level();
        if (level == null) return false;
        Optional<RecipeHolder<CraftingRecipe>> target = target(level, held);
        if (target.isEmpty()) return false;
        Lay set = new Lay(target.get().value());
        int k = set.fits() ? set.cellFor(held) : -1;
        if (k < 0) return false;
        int[] cell = set.cells.get(k);
        ItemStack here = stump.item(cell[0], cell[1]);
        if (here.isEmpty()) stump.setItem(cell[0], cell[1], held.copyWithCount(1));
        else here.grow(1);   // a tray place holds every unit of its ingredient
        if (who.spends()) held.shrink(1);
        stump.sound(SoundEvents.WOOD_HIT, 0.6f, 1.4f);
        stump.changed();
        return true;
    }

    /** One craft of the ordered recipe from the set on the grid; false when it isn't laid out or is beyond the worker. */
    boolean stroke(Worker who) {
        ServerLevel level = level();
        if (level == null || !Worktop.get(level, pos(), MADE).isEmpty()) return false;
        Optional<RecipeHolder<CraftingRecipe>> target = target(level);
        CraftingStumpBlockEntity.Match m = stump.matchNow();
        if (target.isEmpty() || m == null || !m.holder().id().equals(target.get().id())) return false;
        CraftingStumpBlockEntity.Layout layout = m.layout();
        RecipeHolder<CraftingRecipe> h = m.holder();
        if (!stump.underItsSky(h)) {   // a night or moon working waits for its sky (#2904)
            who.cue(p -> Cue.no(p, pos(), Why.TIME));
            return false;
        }
        if (m.fit() != null) {
            if (m.fit().self()) return false;   // an upgrade in place is a player's to make
            if (!TrayWork.workerStroke(stump, m.fit())) return true;   // a stroke of the work, the set not done yet
        }
        RecipeSkills.Rule rule = RecipeSkills.INSTANCE.rule(h.id());
        ServerPlayer student = who.asPlayer().orElse(null);
        int skillLevel = rule == null ? 0 : student == null ? who.level(rule.skill()) : Teaching.level(student,rule.skill());
        if (rule != null && !rule.allows(skillLevel)) {
            if (student != null) {
                Teaching.failed(student,rule.skill(),rule.level(),"level");
                Teaching.finish(student);
            }
            who.cue(p -> Cue.no(p, pos(), Why.UNSKILLED));
            return false;
        }
        ItemStack out = h.value().assemble(layout.input(), level.registryAccess());
        if (out.isEmpty()) return false;
        if (rule != null && rule.reach(skillLevel).botches(level.random.nextDouble())) {
            if (student != null) {
                Teaching.failed(student,rule.skill(),rule.level(),"level");
                Teaching.finish(student);
                if (Teaching.patient(student)) return false;
            }
            // a worker reaching above their skill botches like a player does (ReachRules): the set is spent
            var spent=stump.spend(layout, h, who::receive, false);
            var operation=stump.assembly();
            if (operation != null) {
                operation.add(h.id(), spent, ItemStack.EMPTY, ItemStack.EMPTY);
                operation.finish("spent");
            }
            who.cue(p -> Cue.no(p, pos(), Why.UNSKILLED));
            stump.changed();
            return true;
        }
        var spent = stump.spend(layout, h, who::receive, false);
        List<ItemStack> consumed = spent.consumed();
        GrownWhere.carry(out, consumed);   // tainted ingredients taint it, as at a player's craft (#2456, #2811)
        LandContamination.carryFrom(out, consumed);   // hot ones load it (#2797, #2811)
        // a Cooking station's dish is stamped with its batch day (and, by a player, a grade)
        Skill trains = StationAssignments.INSTANCE.station(stump.station()).skill();
        if (trains == Skill.COOKING && FoodStacks.food(out) != null) {
            com.cybersicilian.exile_core.food.DishIngredients.record(out,consumed);
            ServerPlayer cook = who.asPlayer().orElse(null);
            if (cook == null) Cooking.dishCooked(null, out, level, null);
            else Cooking.dishCooked(cook, out, level, null, Cooking.withFlavor(Cooking.rollGrade(cook), consumed),
                    Cooking.baseLevel(cook));   // the flavor of what went in (#3032)
        }
        com.cybersicilian.exile_core.lumber.Joinery.finish(out,consumed);
        if (student != null) {
            com.cybersicilian.exile_core.skills.Overachiever.made(student,out,rule == null ? trains : rule.skill());
            com.cybersicilian.exile_core.skills.TextileWork.sew(student,out,consumed);
            com.cybersicilian.exile_core.skills.Workshop.crafted(student,out);
            Teaching.finish(student);
        }
        var operation=stump.assembly();
        if (operation != null) {
            operation.add(h.id(), spent, out, ItemStack.EMPTY);
            boolean accepted = Worktop.placeIfEmpty(level, pos(), MADE, out, MADE_AT);
            if (!accepted) who.receive(out.copy());
            operation.finish(accepted ? "worktop" : "worker");
        } else Worktop.place(level, pos(), MADE, out, MADE_AT);
        beat(who, stump.kind());   // the body's beat (#2884)
        stump.sound(SoundEvents.WOOD_HIT, 0.9f, 0.8f);
        stump.crafted(out);
        stump.changed();
        return true;
    }

    /**
     * The beat a craft at this kind of station shows (#2884): the prep table kneads, the arcana bench writes, the sewing table stitches, and the
     * stump and joinery benches tap the joint home with a mallet.
     */
    static void beat(Worker who, StationKind kind) {
        if (kind == StationKind.PREP_TABLE) Beats.beat(who, WorkBeat.KNEAD, "kitchen");
        else if (kind == StationKind.ARCANA_BENCH || kind == StationKind.HEARTBLOOD_ALTAR) Beats.beat(who, WorkBeat.INSCRIBE, "arcana");
        else if (kind == StationKind.SEWING_TABLE) Beats.beat(who, WorkBeat.BIND, "textile");   // needle and thread (#1809)
        else Beats.beat(who, WorkBeat.TAP, "joinery");
    }

    ItemStack take() {
        ServerLevel level = level();
        var out = level == null ? ItemStack.EMPTY : Worktop.take(level, pos(), MADE);
        TableWork.taken(stump, out, false);
        return out;
    }

    /** A player's use on the station's side gathers what a worker left made on it; false when there was none. */
    static boolean gather(ServerPlayer player, CraftingStumpBlockEntity stump) {
        if (!(stump.getLevel() instanceof ServerLevel level)) return false;
        ItemStack made = Worktop.take(level, stump.getBlockPos(), MADE, player);
        if (made.isEmpty()) return false;
        TableWork.taken(stump, made, true);
        player.getInventory().placeItemBackInInventory(made);
        Cue.took(level, stump.getBlockPos());
        return true;
    }

    /** What lay on a cell flies to {@code taker}'s hand from where the bench drew it ({@code client/StumpRenderer}). */
    static void lifted(CraftingStumpBlockEntity stump, int row, int col, ItemStack stack, Entity taker) {
        Direction front = Turned.facing(stump.getBlockState());
        StationKind kind = stump.kind();
        float[] cell = CraftingStumpBlock.cellCentre(kind, front, row, col);
        Vec3 at = Vec3.atBottomCenterOf(stump.getBlockPos()).add(cell[0], kind.top() + 0.01, cell[1]);
        Quaternionf flat = new Quaternionf().rotateY((180 - front.toYRot()) * Mth.DEG_TO_RAD).rotateX(Mth.HALF_PI);
        Handed.fly(taker, List.of(new Handed.Piece(stack, at, flat, 0.88f * kind.cell())));
    }

    /** One set of a recipe against the grid: the cells each ingredient goes on, and what lies there now. */
    private final class Lay {
        List<Ingredient> ings;
        final List<int[]> cells;
        /** A checked recipe's ingredients all take the first kind laid, as the rack lays them ({@code prefer}). */
        @Nullable final ItemStack prefer;

        Lay(CraftingRecipe recipe) {
            ings = RecipeRack.ingredients(recipe);
            List<int[]> laid = RecipeRack.layout(recipe, stump);
            if (laid != null && stump.kind().tray()) {
                // a tray: the station standing in for itself is nobody's to lay; alike units share a place
                List<Ingredient> keep = new ArrayList<>();
                List<int[]> at = new ArrayList<>();
                for (int k = 0; k < laid.size(); k++) {
                    if (laid.get(k)[0] < 0) continue;
                    keep.add(ings.get(k));
                    at.add(laid.get(k));
                }
                ings = keep;
                laid = at;
            }
            cells = laid == null ? List.of() : laid;
            ItemStack first = cells.isEmpty() ? ItemStack.EMPTY : at(0);
            prefer = RecipeRack.checked(recipe) && !first.isEmpty() ? first : null;
        }

        private ItemStack at(int k) {
            return stump.item(cells.get(k)[0], cells.get(k)[1]);
        }

        private Predicate<ItemStack> takes(int k) {
            Ingredient ing = ings.get(k);
            return s -> ing.test(s) && (prefer == null || !ing.test(prefer) || ItemStack.isSameItemSameComponents(s, prefer));
        }

        /** True when everything on the grid is one of this set's ingredients on its own cell (a tray place: as many as share it). */
        boolean fits() {
            if (cells.size() != ings.size()) return false;
            for (int r = 0; r < stump.size(); r++) {
                for (int c = 0; c < stump.size(); c++) {
                    ItemStack here = stump.item(r, c);
                    if (here.isEmpty()) continue;
                    int k = indexOf(r, c);
                    if (k < 0 || here.getCount() > sharing(r, c) || !takes(k).test(here)) return false;
                }
            }
            return true;
        }

        /** How many of the set's units lie on this cell: 1 on a grid, all alike units on a tray place. */
        private int sharing(int r, int c) {
            int n = 0;
            for (int[] cell : cells) if (cell[0] == r && cell[1] == c) n++;
            return n;
        }

        private int indexOf(int r, int c) {
            for (int k = 0; k < cells.size(); k++) if (cells.get(k)[0] == r && cells.get(k)[1] == c) return k;
            return -1;
        }

        /** The units not laid yet: on a cell shared by n units holding m, the last n - m of them. */
        List<Integer> missing() {
            List<Integer> out = new ArrayList<>();
            java.util.Map<Integer, Integer> seen = new java.util.HashMap<>();
            for (int k = 0; k < cells.size(); k++) {
                int key = cells.get(k)[0] * stump.size() + cells.get(k)[1];
                int before = seen.merge(key, 1, Integer::sum) - 1;
                if (at(k).getCount() <= before) out.add(k);
            }
            return out;
        }

        /** The first empty cell whose ingredient takes {@code s}, or -1. */
        int cellFor(ItemStack s) {
            for (int k : missing()) if (takes(k).test(s)) return k;
            return -1;
        }
    }
}
