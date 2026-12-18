package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.growth.Commission;
import com.cybersicilian.exile_command.compat.CommonsJobs;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.compat.CoreStores;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * Craftsfolk make what the builders lack (docs/commissions.md; Ian, 2026-12-18: "Craftsfolk are the ones who can turn
 * raw materials into intermediary goods or furniture"). A bill asks for planks, stairs, doors, glass panes and chairs;
 * the keeper supplies logs, stone and sand. Each round a town's craftsfolk ({@link #CRAFTSFOLK}, those with a trade)
 * turn stock into the works' lack by the game's own crafting and stonecutting recipes, a few batches each
 * ({@link #BATCHES}), straight in the stores: what a batch takes leaves them and what it gives goes in. A town with no
 * craftsfolk makes nothing, and the bill stands as written.
 *
 * <p>The choice of what to make is the pure rule {@link Commission#craft}. Not yet acted out at a bench: the goods
 * change in the stores while the craftsfolk are at work elsewhere (see the doc's open list).
 */
public final class BuildCrafts {
    private BuildCrafts() {}

    /** The trades that make building goods. Gatherers (woodcutter, miner, farmer) bring the raw stock and are not among them. */
    public static final Set<String> CRAFTSFOLK = Set.of("builder", "mason", "smith", "toolsmith", "glassblower", "tailor",
            "fletcher", "mechanic", "dyer", "bookbinder");
    /** Batches one craftsperson manages a round (a round is ten seconds, {@code TownGrowth.GROW_EVERY}). */
    static final int BATCHES = 2;

    private static final Map<RecipeManager, Map<Item, RecipeHolder<?>>> INDEX = new IdentityHashMap<>();

    /** The recipe that makes {@code item}, if crafting or stonecutting has one: the first by id, so the choice is steady. */
    static Optional<RecipeHolder<?>> recipe(ServerLevel level, Item item) {
        RecipeManager manager = level.getRecipeManager();
        if (!INDEX.containsKey(manager)) INDEX.clear();       // a reload made a new manager: drop the old one's index
        Map<Item, RecipeHolder<?>> index = INDEX.computeIfAbsent(manager, m -> {
            Map<Item, RecipeHolder<?>> out = new HashMap<>();
            for (RecipeType<?> type : List.of(RecipeType.CRAFTING, RecipeType.STONECUTTING)) {
                for (RecipeHolder<?> h : m.getRecipes()) {
                    if (h.value().getType() != type || h.value().isSpecial()) continue;
                    ItemStack result = h.value().getResultItem(level.registryAccess());
                    if (result.isEmpty()) continue;
                    out.merge(result.getItem(), h, (a, b) -> a.value().getType() == b.value().getType()
                            ? (a.id().compareTo(b.id()) <= 0 ? a : b) : a);
                }
            }
            return out;
        });
        return Optional.ofNullable(index.get(item));
    }

    /** Whether the town's craftsfolk could make {@code item} at all (there is a recipe); the stock decides when. */
    static boolean makeable(ServerLevel level, Item item) {
        return recipe(level, item).isPresent();
    }

    /**
     * The recipe as the rule reads it, each ingredient settled on the matching item the stores hold most of (the first
     * it accepts when they hold none, so the bill can still name what to bring).
     */
    static Optional<Commission.Recipe> plain(ServerLevel level, Item item, Map<ResourceLocation, Long> stock) {
        return recipe(level, item).map(h -> {
            Recipe<?> r = h.value();
            Map<String, Integer> inputs = new LinkedHashMap<>();
            for (Ingredient in : r.getIngredients()) {
                if (in.isEmpty()) continue;
                Item pick = Items.AIR;
                long most = -1;
                for (ItemStack s : in.getItems()) {
                    long have = stock.getOrDefault(BuiltInRegistries.ITEM.getKey(s.getItem()), 0L);
                    if (have > most) {
                        most = have;
                        pick = s.getItem();
                    }
                }
                if (pick != Items.AIR) inputs.merge(BuiltInRegistries.ITEM.getKey(pick).toString(), 1, Integer::sum);
            }
            return new Commission.Recipe(inputs, r.getResultItem(level.registryAccess()).getCount());
        });
    }

    /**
     * One round for a town: its craftsfolk make what its works lack, and what those goods lack in turn one step down
     * (planks for the stairs), from the stores round the hall. True when anything was made.
     */
    static boolean round(ServerLevel level, CommonsTowns.View town) {
        int hands = CommonsJobs.count(level, town.hall(), CRAFTSFOLK);
        if (hands <= 0) return false;
        Map<Item, Integer> wanted = TownGrowth.wanted(level, town.id(), town.hall());
        if (wanted.isEmpty()) return false;
        TownBuilds.Town builds = TownBuilds.get(level).town(town.id());
        Map<ResourceLocation, Long> stock = TownGrowth.stores(level, builds, town.hall());
        Map<String, Integer> lacking = new HashMap<>();
        Map<String, Commission.Recipe> recipes = new HashMap<>();
        wanted.forEach((item, n) -> lacking.put(BuiltInRegistries.ITEM.getKey(item).toString(), n));
        for (Item item : wanted.keySet()) {
            Optional<Commission.Recipe> r = plain(level, item, stock);
            if (r.isEmpty()) continue;
            String id = BuiltInRegistries.ITEM.getKey(item).toString();
            recipes.put(id, r.get());
            int batches = (wanted.get(item) + r.get().gives() - 1) / Math.max(1, r.get().gives());
            r.get().inputs().forEach((in, each) -> {          // one step down: what the batches need and the stores lack
                ResourceLocation inId = ResourceLocation.parse(in);
                long shortBy = (long) each * batches - stock.getOrDefault(inId, 0L);
                if (shortBy <= 0 || recipes.containsKey(in)) return;
                plain(level, BuiltInRegistries.ITEM.get(inId), stock).ifPresent(sub -> {
                    recipes.put(in, sub);
                    lacking.merge(in, (int) Math.min(Integer.MAX_VALUE, shortBy), Integer::sum);
                });
            });
        }
        Map<String, Long> have = new HashMap<>();
        stock.forEach((id, n) -> have.put(id.toString(), n));
        boolean made = false;
        for (Commission.Made m : Commission.craft(lacking, recipes, have, hands * BATCHES)) {
            boolean paid = true;
            for (Map.Entry<String, Integer> in : m.took().entrySet()) {
                Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(in.getKey()));
                int got = CoreStores.take(level, town.hall(), TownGrowth.STORES, s -> s.is(item), in.getValue()).getCount();
                paid &= got >= in.getValue();
            }
            if (!paid) continue;                              // the stores changed under us: what was taken is spent, nothing is made
            Item out = BuiltInRegistries.ITEM.get(ResourceLocation.parse(m.item()));
            for (int left = m.gave(); left > 0;) {
                int n = Math.min(left, out.getDefaultMaxStackSize());
                CoreStores.put(level, town.hall(), TownGrowth.STORES, new ItemStack(out, n));
                left -= n;
            }
            made = true;
        }
        return made;
    }
}
