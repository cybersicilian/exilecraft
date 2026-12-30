package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.growth.Commission;
import com.cybersicilian.exile_command.compat.CommonsBuilding;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.role.work.CrewSupply;
import com.cybersicilian.exile_command.role.work.CampNeeds;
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
 * An active founding crew may also fill the bill at the stores, using the same recipes and stock.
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

    private static final Map<RecipeManager, Map<Item, List<RecipeHolder<?>>>> INDEX = new IdentityHashMap<>();

    /** Keep alternatives in stable order. A saw recipe can sort ahead of a perfectly usable hand craft. */
    private static List<RecipeHolder<?>> routes(ServerLevel level, Item item) {
        RecipeManager manager = level.getRecipeManager();
        if (!INDEX.containsKey(manager)) INDEX.clear();
        var index = INDEX.computeIfAbsent(manager, m -> {
            Map<Item, List<RecipeHolder<?>>> out = new HashMap<>();
            for (RecipeHolder<?> h : m.getRecipes()) {
                var type = h.value().getType();
                if (type != RecipeType.CRAFTING && type != RecipeType.STONECUTTING || h.value().isSpecial()) continue;
                ItemStack result = h.value().getResultItem(level.registryAccess());
                if (result.isEmpty() || !result.getComponentsPatch().isEmpty() || h.value().getIngredients().isEmpty()) continue;
                out.computeIfAbsent(result.getItem(), ignored -> new java.util.ArrayList<>()).add(h);
            }
            var order = java.util.Comparator.<RecipeHolder<?>>comparingInt(r -> r.value().getType() == RecipeType.CRAFTING ? 0 : 1)
                    .thenComparing(RecipeHolder::id);
            out.values().forEach(list -> list.sort(order));
            return out;
        });
        return index.getOrDefault(item, List.of());
    }

    static boolean makeable(ServerLevel level, Item item) {
        return plain(level, item, Map.of(), null).isPresent();
    }

    /** Prefer stock in hand, then stock that can actually be worked up, then the first plain recipe for the bill. */
    static Optional<Commission.Recipe> plain(ServerLevel level, Item item, Map<ResourceLocation, Long> stock) {
        return plain(level, item, stock, new HashMap<>());
    }

    private static Optional<Commission.Recipe> plain(ServerLevel level, Item item, Map<ResourceLocation, Long> stock,
                                                      @javax.annotation.Nullable Map<String, Boolean> craftable) {
        java.util.function.Predicate<String> canMake = id -> craftable != null && craftable.computeIfAbsent(id, key -> {
            var input = BuiltInRegistries.ITEM.get(ResourceLocation.parse(key));
            return plain(level, input, stock, null).filter(p -> payable(p, stock)).isPresent();
        });
        Commission.Recipe fallback = null, next = null;
        for (var holder : routes(level, item)) {
            var recipe = ingredients(level, holder.value(), stock, canMake).orElse(null);
            if (recipe == null) continue;
            if (payable(recipe, stock)) return Optional.of(recipe);
            if (fallback == null) fallback = recipe;
            if (next == null && craftable != null && recipe.inputs().entrySet().stream().allMatch(e ->
                    stock.getOrDefault(ResourceLocation.parse(e.getKey()), 0L) >= e.getValue() || canMake.test(e.getKey()))) next = recipe;
        }
        return Optional.ofNullable(next != null ? next : fallback);
    }

    static boolean payable(Commission.Recipe recipe, Map<ResourceLocation, Long> stock) {
        return recipe.inputs().entrySet().stream().allMatch(e ->
                stock.getOrDefault(ResourceLocation.parse(e.getKey()), 0L) >= e.getValue());
    }

    private static Optional<Commission.Recipe> ingredients(ServerLevel level, Recipe<?> r,
            Map<ResourceLocation, Long> stock, java.util.function.Predicate<String> canMake) {
        var slots = new java.util.ArrayList<List<String>>();
        for (Ingredient in : r.getIngredients()) {
            if (in == Ingredient.EMPTY) continue;
            var choices = new java.util.ArrayList<String>();
            for (ItemStack s : in.getItems()) {
                if (s.isEmpty() || s.is(Items.BARRIER) || s.isDamageableItem() || s.hasCraftingRemainingItem()
                        || !s.getComponentsPatch().isEmpty() || !in.test(s)) continue;
                choices.add(BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
            }
            slots.add(choices);
        }
        var result = r.getResultItem(level.registryAccess());
        if (!result.getComponentsPatch().isEmpty()) return Optional.empty();
        return Commission.ingredients(slots, result.getCount(), k -> stock.getOrDefault(ResourceLocation.parse(k), 0L), canMake);
    }

    /** One trip's work: what to take from the stores, and what the bench turns it into. */
    public record Batch(Item item, Map<Item, Integer> took, int gave, int batches, boolean fitting,
                        ItemStack product, boolean whittle, int duration, ItemStack remainder) {
        public Batch(Item item, Map<Item, Integer> took, int gave, int batches, boolean fitting,
                     ItemStack product, boolean whittle, int duration) {
            this(item, took, gave, batches, fitting, product, whittle, duration, ItemStack.EMPTY);
        }

        public Batch(Item item, Map<Item, Integer> took, int gave, int batches, boolean fitting) {
            this(item, took, gave, batches, fitting, ItemStack.EMPTY, false, 0);
        }

        public String skill() {
            if (!product.isEmpty()) return "smithing";
            return item == CampNeeds.item(CampNeeds.BREAD) ? "cooking" : "construction";
        }
    }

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
     * goods take up to two crafts down, or five for a first shelter), less what other craftsfolk have in hand, as far as the stores
     * can pay, at most {@link #CARRY} batches. Empty when there is nothing to make or nothing to make it from.
     */
    public static Optional<Batch> claim(ServerLevel level, CommonsTowns.View town, UUID who) {
        long now = level.getGameTime();
        Long quiet = QUIET.get(town.id());
        if (quiet != null && now >= quiet - RELOOK && now < quiet) return Optional.empty();
        HELD.values().removeIf(h -> now >= h.until() || now < h.until() - HOLD);
        HELD.remove(who);
        Map<Item, Integer> wanted = TownGrowth.wanted(level, town.id(), town.hall());
        boolean settling = net.neoforged.fml.ModList.get().isLoaded("exile_commons")
                && CommonsBuilding.pioneering(level, town.id());
        if (wanted.isEmpty() && !settling) return quiet(town, now);
        TownBuilds.Town builds = TownBuilds.get(level).town(town.id());
        Map<ResourceLocation, Long> stock = TownGrowth.physicalStores(level, builds, town.hall());
        var camp = settling ? new CampWorkshop(stock) : null;
        if (camp != null) {
            var need = CrewSupply.read(level, new CommonsRoles.Home(town.id(), town.hall())).camp();
            var task = camp.first(level, need, id -> HELD.values().stream().anyMatch(h ->
                    h.town().equals(town.id()) && id.equals(h.item())));
            if (task.isPresent()) {
                var b = task.get();
                HELD.put(who, new Held(town.id(), BuiltInRegistries.ITEM.getKey(b.item()).toString(), b.gave(), now + HOLD));
                return task;
            }
            stock = camp.forFittings(need);
            camp = new CampWorkshop(stock);
        }
        Map<String, Integer> inFlight = new HashMap<>();
        for (Held held : HELD.values())
            if (held.town().equals(town.id())) inFlight.merge(held.item(), held.gave(), Integer::sum);
        var next = quote(level, wanted, stock, inFlight, camp);
        if (next.isEmpty()) return quiet(town, now);
        var batch = next.get();
        HELD.put(who, new Held(town.id(), BuiltInRegistries.ITEM.getKey(batch.item()).toString(), batch.gave(), now + HOLD));
        return next;
    }

    /** Price just the next delivery. Quoting never claims a task or removes anything from a store. */
    static Optional<Batch> quote(ServerLevel level, Map<Item, Integer> wanted, Map<ResourceLocation, Long> stock,
                                 Map<String, Integer> inFlight, @javax.annotation.Nullable CampWorkshop camp) {
        boolean settling = camp != null;
        Map<String, Integer> orders = new HashMap<>();
        Map<String, Commission.Recipe> recipes = new HashMap<>();
        var available = new HashMap<String, Boolean>();
        var index = new HashMap<String, Optional<Commission.Recipe>>();
        wanted.forEach((item, n) -> orders.put(BuiltInRegistries.ITEM.getKey(item).toString(), n));
        Map<String, Integer> lacking = Commission.supplies(orders, k -> stock.getOrDefault(ResourceLocation.parse(k), 0L),
                id -> index.computeIfAbsent(id, k -> {
                    var normal = plain(level, BuiltInRegistries.ITEM.get(ResourceLocation.parse(k)), stock, available);
                    return camp == null ? normal : camp.route(k, normal);
                }), settling ? 5 : 2);
        if (settling && CampNeeds.count(stock, CampNeeds.BLADE) == 0) lacking.keySet().removeIf(CampWorkshop::whittle);
        lacking.keySet().forEach(id -> index.getOrDefault(id, Optional.empty()).ifPresent(r -> recipes.put(id, r)));
        inFlight.forEach((id, count) -> lacking.computeIfPresent(id, (k, n) -> n > count ? n - count : null));
        Map<String, Long> have = new HashMap<>();
        stock.forEach((id, n) -> have.put(id.toString(), n));
        List<Commission.Made> made = Commission.craft(lacking, recipes, have, CARRY);
        if (made.isEmpty()) return Optional.empty();
        Commission.Made m = made.get(0);
        Map<Item, Integer> took = new LinkedHashMap<>();
        m.took().forEach((id, n) -> took.put(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)), n));
        Item output = BuiltInRegistries.ITEM.get(ResourceLocation.parse(m.item()));
        // Keep ingredients such as boards in physical stores while another order needs them at a bench.
        boolean fitting = wanted.containsKey(output) && recipes.values().stream()
                .noneMatch(recipe -> recipe.inputs().containsKey(m.item()));
        boolean whittle = settling && CampWorkshop.whittle(m.item());
        if (whittle) took.put(CampNeeds.item(CampNeeds.BLADE), 1);
        return Optional.of(new Batch(output, Map.copyOf(took), m.gave(), m.batches(), fitting && !whittle, ItemStack.EMPTY,
                whittle, settling ? CampWorkshop.duration(m.item()) : 0));
    }

    private static Optional<Batch> quiet(CommonsTowns.View town, long now) {
        QUIET.put(town.id(), now + RELOOK);
        return Optional.empty();
    }

    /** Renew a batch only on real work. A late carrier cannot recreate a claim already handed off. */
    public static void progress(ServerLevel level, UUID who) {
        long now = level.getGameTime();
        HELD.computeIfPresent(who, (ignored, h) -> now < h.until() && now >= h.until() - HOLD
                ? new Held(h.town(), h.item(), h.gave(), now + HOLD) : null);
    }

    /** The craftsperson is done with what they held (made, or given up). */
    public static void release(UUID who) {
        HELD.remove(who);
    }
}
