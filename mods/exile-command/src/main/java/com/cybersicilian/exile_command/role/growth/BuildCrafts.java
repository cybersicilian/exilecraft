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
import java.util.UUID;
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
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Craftsfolk make what the builders lack (docs/commissions.md; Ian, 2026-12-18: "Craftsfolk are the ones who can turn
 * raw materials into intermediary goods or furniture"). A bill asks for planks, stairs, doors, glass panes and chairs;
 * the keeper supplies logs, stone and sand. A craftsperson ({@link #CRAFTSFOLK}) with nothing of their own trade more
 * pressing takes a batch here ({@link #claim}), carries its stock from the stores to their bench, works it there and
 * carries the goods back ({@code role.work.BenchCraft}, #3621), by the game's own crafting and stonecutting recipes.
 * A town with no craftsfolk makes nothing, and the bill stands as written.
 *
 * <p>The choice of what to make is the pure rule {@link Commission#craft}.
 */
public final class BuildCrafts {
    private BuildCrafts() {}

    /**
     * The trades that make building goods (the work goal {@code make_building_goods} lists the same). Gatherers
     * (woodcutter, miner, farmer) bring the raw stock, and builders raise the walls; neither is among them.
     */
    public static final Set<String> CRAFTSFOLK = Set.of("mason", "smith", "toolsmith", "armorer", "weaponsmith", "glassblower",
            "tailor", "fletcher", "dyer", "bookbinder");
    /** Batches one craftsperson carries the stock for in one trip to the bench. */
    static final int CARRY = 8;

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

    /** One trip's work: what to take from the stores, and what the bench turns it into. */
    public record Batch(Item item, Map<Item, Integer> took, int gave, int batches) {}

    private record Held(UUID town, String item, int gave, long until) {}

    /** What each craftsperson has in hand, so two don't make the same goods; a claim lapses after {@link #HOLD} ticks. */
    private static final Map<UUID, Held> HELD = new HashMap<>();
    /** Towns with nothing to make, and when to look again: a look reads every store in the town. */
    private static final Map<UUID, Long> QUIET = new HashMap<>();

    static {
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            INDEX.clear();
            HELD.clear();
            QUIET.clear();
        });
    }

    static final int HOLD = 1200, RELOOK = 200;

    /**
     * The next goods for the craftsperson {@code who} to make for {@code town}: what its works lack (and what those
     * goods lack one step down: planks for the stairs), less what other craftsfolk have in hand, as far as the stores
     * can pay, at most {@link #CARRY} batches. Empty when there is nothing to make or nothing to make it from.
     */
    public static Optional<Batch> claim(ServerLevel level, CommonsTowns.View town, UUID who) {
        long now = level.getGameTime();
        Long quiet = QUIET.get(town.id());
        if (quiet != null && now >= quiet - RELOOK && now < quiet) return Optional.empty();
        HELD.values().removeIf(h -> now >= h.until() || now < h.until() - HOLD);
        HELD.remove(who);
        Map<Item, Integer> wanted = TownGrowth.wanted(level, town.id(), town.hall());
        if (wanted.isEmpty()) return quiet(town, now);
        TownBuilds.Town builds = TownBuilds.get(level).town(town.id());
        Map<ResourceLocation, Long> stock = TownGrowth.physicalStores(level, builds, town.hall());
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
        for (Held h : HELD.values()) {                        // in another's hands already
            if (h.town().equals(town.id())) lacking.computeIfPresent(h.item(), (k, n) -> n - h.gave() > 0 ? n - h.gave() : null);
        }
        Map<String, Long> have = new HashMap<>();
        stock.forEach((id, n) -> have.put(id.toString(), n));
        List<Commission.Made> made = Commission.craft(lacking, recipes, have, CARRY);
        if (made.isEmpty()) return quiet(town, now);
        Commission.Made m = made.get(0);
        Map<Item, Integer> took = new LinkedHashMap<>();
        m.took().forEach((id, n) -> took.put(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)), n));
        HELD.put(who, new Held(town.id(), m.item(), m.gave(), now + HOLD));
        return Optional.of(new Batch(BuiltInRegistries.ITEM.get(ResourceLocation.parse(m.item())), took, m.gave(), m.batches()));
    }

    private static Optional<Batch> quiet(CommonsTowns.View town, long now) {
        QUIET.put(town.id(), now + RELOOK);
        return Optional.empty();
    }

    /** The craftsperson is done with what they held (made, or given up). */
    public static void release(UUID who) {
        HELD.remove(who);
    }
}
