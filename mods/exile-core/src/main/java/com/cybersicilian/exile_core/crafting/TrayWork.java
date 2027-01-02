package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.station.Bill;
import com.cybersicilian.exile.rules.station.StationLadder;
import com.cybersicilian.exile_core.crafting.tier.StationLadders;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/**
 * The parts tray of a station past the stump (docs/crafting-stations.md; Ian, 2026-12-03: "I don't want any system at
 * that level to use a bland crafting grid"). The top holds the makings a stack per place, along its back edge; how many
 * places it has comes from the tier the station stands at ({@link StationTiers}). A recipe is read as a bill of
 * materials ({@link Bill}): the shape it draws doesn't matter, its kinds and counts do, and the pattern's size only
 * says which tier it needs. The work is strokes at the front edge, more for a bigger bill and fewer at a higher tier,
 * and what comes off a finer station in skilled hands is finer: a chance of one more of a stackable result.
 *
 * <p><b>Upgrade in place.</b> A recipe whose result is the next tier's station and which takes this station as an
 * ingredient (the engineering bench takes a workbench) is made <i>on</i> it: the station stands in for itself, and the
 * craft turns the block into the next tier where it stands, its tray and shelf kept.
 */
final class TrayWork {
    private TrayWork() {}

    /** One way the tray makes a recipe: which place serves each pattern slot, how many units, the tier it needs. */
    record Fit(RecipeHolder<CraftingRecipe> holder, CraftingStumpBlockEntity.Layout layout, int units, int rank, boolean self) {}

    // ---- Matching ------------------------------------------------------------------------------------------

    /**
     * What the tray makes now, or null. Every recipe the station may make is read as a bill; the one picked last
     * ({@code last}) wins a tie, then the station's own, then one that uses the tray exactly once.
     */
    @Nullable
    static Fit match(CraftingStumpBlockEntity be) { return match(be, null); }

    @Nullable
    static Fit match(CraftingStumpBlockEntity be, @Nullable BatchRecipes batch) {
        return search(be, batch).fit();
    }

    /** A tier refusal only when the ingredients fit and no usable recipe wins. */
    record Search(@Nullable Fit fit, int required) {
        static final Search EMPTY = new Search(null, 0);
    }

    static Search search(CraftingStumpBlockEntity be, @Nullable BatchRecipes batch) {
        Level level = be.getLevel();
        if (level == null) return Search.EMPTY;
        int places = be.places();
        int[] counts = new int[places];
        ItemStack[] items = new ItemStack[places];
        int laid = 0, total = 0;
        for (int p = 0; p < places; p++) {
            items[p] = be.items().get(p);
            counts[p] = items[p].getCount();
            if (counts[p] > 0) { laid++; total += counts[p]; }
        }
        if (laid == 0) return Search.EMPTY;
        Optional<StationLadder> ladder = StationLadders.INSTANCE.forStation(be.station());
        int built = level.isClientSide || ladder.isEmpty() ? Integer.MAX_VALUE
                : StationTiers.at(level, be.getBlockPos(), be.station()).map(StationTiers.Standing::built).orElse(1);
        Fit best = null;
        int required = Integer.MAX_VALUE;
        int bestScore = -1;
        ItemStack first = items[firstLaid(counts)];
        var candidates = batch == null ? level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)
                : batch.candidates(level, first.getItem());
        for (RecipeHolder<CraftingRecipe> h : candidates) {
            CraftingRecipe r = h.value();
            if (!(r instanceof ShapedRecipe) && !(r instanceof ShapelessRecipe) || r.isSpecial()) continue;
            List<Ingredient> ings = RecipeRack.ingredients(r);
            if (ings.isEmpty() || ings.size() > total + 1 || ings.size() < laid) continue;
            if (!anyTakes(ings, first)) continue;
            if (!StationAssignments.INSTANCE.allows(be.station(), h, level.registryAccess())) continue;
            Fit fit = fit(be, h, ings, items, counts, ladder.orElse(null));
            if (fit == null) continue;
            if (fit.rank() > built) {
                required = Math.min(required, fit.rank());
                continue;
            }
            int score = (h.id().equals(be.last()) ? 4 : 0)
                    + (StationAssignments.INSTANCE.owns(be.station(), h, level.registryAccess()) ? 2 : 0)
                    + (fit.units() == total ? 1 : 0);
            if (score > bestScore) {
                best = fit;
                bestScore = score;
            }
        }
        return new Search(best, best == null && required != Integer.MAX_VALUE ? required : 0);
    }

    private static int firstLaid(int[] counts) {
        for (int p = 0; p < counts.length; p++) if (counts[p] > 0) return p;
        return 0;
    }

    private static boolean anyTakes(List<Ingredient> ings, ItemStack s) {
        for (Ingredient i : ings) if (i.test(s)) return true;
        return false;
    }

    /** The tray read as one set of {@code h}, or null. */
    @Nullable
    static Fit fit(CraftingStumpBlockEntity be, RecipeHolder<CraftingRecipe> h, List<Ingredient> ings,
                           ItemStack[] items, int[] counts, @Nullable StationLadder ladder) {
        Level level = be.getLevel();
        CraftingRecipe r = h.value();
        int self = selfUnit(be, r, ings);
        List<Integer> units = new ArrayList<>();
        for (int k = 0; k < ings.size(); k++) if (k != self) units.add(k);
        int[] place = Bill.assign(units.size(), counts, (u, p) -> ings.get(units.get(u)).test(items[p]));
        if (place == null) return null;
        int[] placeOf = new int[ings.size()];
        Arrays.fill(placeOf, -1);
        for (int u = 0; u < units.size(); u++) placeOf[units.get(u)] = place[u];
        CraftingStumpBlockEntity.Layout layout = input(be, r, placeOf, items);
        if (!r.matches(layout.input(), level)) return null;
        int laid = 0;
        for (int c : counts) if (c > 0) laid++;
        int rank = ladder == null ? 1 : ladder.needs(TierWork.ring(r), laid).orElse(Integer.MAX_VALUE);
        return new Fit(h, layout, units.size(), rank, self >= 0);
    }

    /** The recipe's own input, each pattern slot holding one of the item its place holds (the station for itself). */
    private static CraftingStumpBlockEntity.Layout input(CraftingStumpBlockEntity be, CraftingRecipe r, int[] placeOf, ItemStack[] items) {
        ItemStack own = new ItemStack(be.getBlockState().getBlock().asItem());
        int w, h;
        List<Ingredient> slots;
        if (r instanceof ShapedRecipe shaped) {
            w = shaped.getWidth();
            h = shaped.getHeight();
            slots = shaped.getIngredients();
        } else {
            slots = RecipeRack.ingredients(r);
            w = slots.size();
            h = 1;
        }
        List<ItemStack> list = new ArrayList<>(w * h);
        int[] cellOf = new int[w * h];
        int k = 0;
        for (int i = 0; i < w * h; i++) {
            cellOf[i] = -1;
            if (slots.get(i).isEmpty()) { list.add(ItemStack.EMPTY); continue; }
            int p = placeOf[k++];
            list.add(p < 0 ? own.copy() : items[p].copyWithCount(1));
            cellOf[i] = p;
        }
        return new CraftingStumpBlockEntity.Layout(CraftingInput.of(w, h, list), cellOf);
    }

    /** The ingredient the station stands in for itself when the recipe makes its upgrade, or -1. */
    static int selfUnit(CraftingStumpBlockEntity be, CraftingRecipe r, List<Ingredient> ings) {
        Item next = upgradeItem(be);
        if (next == null || be.getLevel() == null || !r.getResultItem(be.getLevel().registryAccess()).is(next)) return -1;
        ItemStack own = new ItemStack(be.getBlockState().getBlock().asItem());
        for (int k = 0; k < ings.size(); k++) if (ings.get(k).test(own)) return k;
        return -1;
    }

    /** The next tier's station item, when the ladder upgrades this block in place. */
    @Nullable
    static Item upgradeItem(CraftingStumpBlockEntity be) {
        return StationLadders.INSTANCE.forStation(be.station())
                .flatMap(l -> l.upgrade(be.station().toString()))
                .map(t -> BuiltInRegistries.ITEM.get(ResourceLocation.parse(t.station())))
                .filter(i -> i != Items.AIR).orElse(null);
    }

    // ---- The rack's layout ---------------------------------------------------------------------------------

    /**
     * Where the rack lays each of a recipe's ingredients ({@link RecipeRack#ingredients} order): alike ingredients
     * share a place, in order along the tray; the one the station stands in for gets {-1, -1}. Null when the recipe
     * isn't shaped or shapeless, or its kinds outnumber the places.
     */
    @Nullable
    static List<int[]> layout(CraftingRecipe r, CraftingStumpBlockEntity be) {
        if (!(r instanceof ShapedRecipe) && !(r instanceof ShapelessRecipe)) return null;
        List<Ingredient> ings = RecipeRack.ingredients(r);
        int self = be.getLevel() == null ? -1 : selfUnit(be, r, ings);
        Map<String, Integer> placeOf = new HashMap<>();
        List<int[]> out = new ArrayList<>();
        for (int k = 0; k < ings.size(); k++) {
            if (k == self) { out.add(new int[]{-1, -1}); continue; }
            int p = placeOf.computeIfAbsent(key(ings.get(k)), x -> placeOf.size());
            if (p >= be.places()) return null;
            out.add(new int[]{p / be.size(), p % be.size()});
        }
        return out;
    }

    private static String key(Ingredient ing) {
        return Arrays.stream(ing.getItems()).map(s -> BuiltInRegistries.ITEM.getKey(s.getItem()).toString()).sorted()
                .collect(Collectors.joining(","));
    }

    // ---- The work ------------------------------------------------------------------------------------------

    /**
     * One stroke of the work at the front edge. True when this stroke finishes the set's work and it may be made;
     * otherwise the stroke shows how far along the work is.
     */
    static boolean stroke(ServerPlayer player, CraftingStumpBlockEntity be, Fit fit) {
        int need = strokesFor(be, fit);
        int done = strokeOnce(be, fit);
        StumpWork.beat(com.cybersicilian.exile_core.work.Worker.of(player), be.kind());   // the body's beat (#2884)
        if (done >= need) {
            be.resetStrokes();
            return true;
        }
        Cue.glance(player, be.getBlockPos(), Cue.Gauge.PROGRESS, done / (double) need,
                fit.holder().value().getResultItem(be.getLevel().registryAccess()));
        return false;
    }

    /** A worker's stroke (station work, docs/station-work.md): the same count, with no glance to show. */
    static boolean workerStroke(CraftingStumpBlockEntity be, Fit fit) {
        if (strokeOnce(be, fit) < strokesFor(be, fit)) return false;
        be.resetStrokes();
        return true;
    }

    /** Strokes the set for {@code fit} takes at the tier the station stands at. */
    static int strokesFor(CraftingStumpBlockEntity be, Fit fit) {
        return TierWork.standing(be).map(s -> s.strokes(fit.units())).orElse(1);
    }

    /** One stroke's sound and chips; returns the strokes on this set so far. */
    private static int strokeOnce(CraftingStumpBlockEntity be, Fit fit) {
        int done = be.stroked(fit.holder().id());
        if (be.kind() == StationKind.HEARTBLOOD_ALTAR) {
            pulse(be, done / (float) strokesFor(be, fit));
            return done;
        }
        be.sound(SoundEvents.WOOD_HIT, 0.8f, 0.7f + 0.1f * (done % 3));
        if (be.getLevel() instanceof ServerLevel sl) {
            BlockPos pos = be.getBlockPos();
            sl.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + be.kind().top() + 0.05, pos.getZ() + 0.5,
                    3, 0.15, 0.02, 0.15, 0.05);
        }
        return done;
    }

    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.93f, 0.03f, 0.12f), 0.8f);

    /** The seal closes around the preview as the work progresses. No ticking particle emitter. */
    private static void pulse(CraftingStumpBlockEntity be, float progress) {
        if (!(be.getLevel() instanceof ServerLevel level)) return;
        be.sound(SoundEvents.WARDEN_HEARTBEAT, 1.2f, 0.8f + 0.5f * progress);
        BlockPos pos = be.getBlockPos();
        double radius = 0.55 - 0.4 * progress;
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 6;
            level.sendParticles(BLOOD, pos.getX() + 0.5 + radius * Math.cos(angle),
                    pos.getY() + be.kind().top() + 0.08 + 0.24 * progress,
                    pos.getZ() + 0.5 + radius * Math.sin(angle), 1, 0, 0, 0, 0);
        }
    }

    // ---- Upgrade in place ----------------------------------------------------------------------------------

    /** Whether making {@code out} by {@code fit} turns this station into its next tier. */
    static boolean upgrades(CraftingStumpBlockEntity be, Fit fit, ItemStack out) {
        Item next = upgradeItem(be);
        return fit.self() && next != null && out.is(next);
    }

    /** Turns the station into the next tier where it stands: the same facing, its tray and shelf carried over. */
    static void upgrade(CraftingStumpBlockEntity be) {
        Level level = be.getLevel();
        Item next = upgradeItem(be);
        if (level == null || next == null || !(Block.byItem(next) instanceof CraftingStumpBlock block)) return;
        BlockPos pos = be.getBlockPos();
        BlockState old = be.getBlockState();
        CompoundTag kept = be.saveWithoutMetadata(level.registryAccess());
        be.emptyForUpgrade();   // so the old block drops nothing as it goes
        level.setBlock(pos, block.defaultBlockState().setValue(CraftingStumpBlock.FACING, old.getValue(CraftingStumpBlock.FACING)), Block.UPDATE_ALL);
        StationTiers.forget(level, pos);
        if (level.getBlockEntity(pos) instanceof CraftingStumpBlockEntity nu) {
            nu.loadWithComponents(kept, level.registryAccess());
            nu.changed();
        }
        level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, net.minecraft.sounds.SoundSource.BLOCKS, 1.0f, 0.9f);
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 12, 0.3, 0.1, 0.3, 0.02);
        }
    }
}
