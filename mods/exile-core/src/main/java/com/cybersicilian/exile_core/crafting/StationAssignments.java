package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.FoodTier;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.FoodTable;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * Which station each crafting recipe belongs to (design: Crafting, "every shaped and shapeless recipe is assigned to a
 * station, by mod and output tag, in one data file"), from {@code data/<ns>/exile/stations/*.json}, one file per
 * station:
 * <pre>{ "station": "exile_core:crafting_stump", "skill": "construction", "xp_per_ingredient": 0.5, "reach": 4,
 *   "cell_costs": { "3": { "tag": "exile_core:coins/garnet", "count": 3 } }, "default": true,
 *   "recipes": ["minecraft:stick"], "mods": ["minecraft"], "output_tags": ["minecraft:planks"] }</pre>
 * {@code "output_food_tiers": ["campfire", "cooked", "complex"]} claims every recipe whose result has a food-table row
 * of one of those tiers (the kitchen's prep table takes the dishes this way, so a new food mod needs no station line).
 * A recipe id wins over an id ending in {@code *}, which wins over an output tag, then a food tier, then a mod; a recipe
 * nothing names goes to the {@code "default": true} station. A recipe crafts only at its station, with three
 * allowances: any station also does what your own grid ({@link #HAND}) does; your own grid does any one-ingredient
 * recipe no file names; and a station's {@code "also": [station...]} makes those stations' recipes too (your own grid
 * makes the stump's, the table's, Ian 2026-11-29; a later workbench or bench keeps its own).
 */
public final class StationAssignments extends SimpleJsonResourceReloadListener {
    public static final StationAssignments INSTANCE = new StationAssignments();
    /** Your own grid: the inventory's, once a perk opens it (and any vanilla crafting menu, which counts as no station). */
    public static final ResourceLocation HAND = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "hand");
    public static final ResourceLocation STUMP = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "crafting_stump");
    /** The kitchen's prep table: dishes, by food tier (its station file). */
    public static final ResourceLocation PREP = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "prep_table");

    public record Cost(TagKey<Item> tag, int count) {}

    public record Station(ResourceLocation id, Skill skill, double xpPerIngredient, int reach, Map<Integer, Cost> cellCosts) {
        @Nullable public Cost cellCost(int ring) { return cellCosts.get(ring); }
    }

    public record Assignment(ResourceLocation station, boolean named) {}

    /** Used until the data loads (or if a pack drops the file): the design's Act 0 numbers. */
    private static final Station STUMP_FALLBACK = new Station(STUMP, Skill.CONSTRUCTION, 0.5, 4,
            Map.of(3, new Cost(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "coins/garnet")), 3)));

    private final Map<ResourceLocation, Station> stations = new HashMap<>();
    private final Map<ResourceLocation, ResourceLocation> byRecipe = new HashMap<>();
    private final List<Map.Entry<String, ResourceLocation>> byPrefix = new ArrayList<>();
    private final List<Map.Entry<TagKey<Item>, ResourceLocation>> byOutputTag = new ArrayList<>();
    /** Food tier -> station: a recipe whose result has a food-table row of that tier (the prep table's dishes). */
    private final Map<FoodTier, ResourceLocation> byFoodTier = new EnumMap<>(FoodTier.class);
    private final Map<String, ResourceLocation> byMod = new HashMap<>();
    /** Station -> the other stations whose recipes it also makes. */
    private final Map<ResourceLocation, Set<ResourceLocation>> also = new HashMap<>();
    private ResourceLocation fallback = STUMP;

    private StationAssignments() { super(new Gson(), "exile/stations"); }

    /** Loads the files directly (a remote client's copy, from {@code viewer/ViewerTables}). */
    public void load(Map<ResourceLocation, JsonElement> files) { apply(files, null, null); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        stations.clear();
        byRecipe.clear();
        byPrefix.clear();
        byOutputTag.clear();
        byFoodTier.clear();
        byMod.clear();
        also.clear();
        RecipeRack.clearIndex();
        specificity.clear(); // tags and recipes reload with the stations
        fallback = STUMP;
        files.forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                ResourceLocation id = ResourceLocation.parse(o.get("station").getAsString());
                Skill skill = Skill.named(o.has("skill") ? o.get("skill").getAsString() : "construction");
                Map<Integer, Cost> costs = new HashMap<>();
                if (o.has("cell_costs")) {
                    for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("cell_costs").entrySet()) {
                        JsonObject c = e.getValue().getAsJsonObject();
                        costs.put(Integer.parseInt(e.getKey()), new Cost(
                                TagKey.create(Registries.ITEM, ResourceLocation.parse(c.get("tag").getAsString())),
                                c.has("count") ? c.get("count").getAsInt() : 1));
                    }
                }
                stations.put(id, new Station(id, skill, o.has("xp_per_ingredient") ? o.get("xp_per_ingredient").getAsDouble() : 0.5,
                        o.has("reach") ? o.get("reach").getAsInt() : 4, costs));
                if (o.has("default") && o.get("default").getAsBoolean()) fallback = id;
                if (o.has("recipes")) for (JsonElement e : o.getAsJsonArray("recipes")) {
                    String r = e.getAsString();
                    if (r.endsWith("*")) byPrefix.add(Map.entry(r.substring(0, r.length() - 1), id));
                    else byRecipe.put(ResourceLocation.parse(r), id);
                }
                if (o.has("output_tags")) for (JsonElement e : o.getAsJsonArray("output_tags")) {
                    byOutputTag.add(Map.entry(TagKey.create(Registries.ITEM, ResourceLocation.parse(e.getAsString())), id));
                }
                if (o.has("output_food_tiers")) for (JsonElement e : o.getAsJsonArray("output_food_tiers")) {
                    byFoodTier.put(FoodTier.byId(e.getAsString()).orElseThrow(() -> new IllegalArgumentException(
                            "unknown food tier " + e.getAsString())), id);
                }
                if (o.has("mods")) for (JsonElement e : o.getAsJsonArray("mods")) byMod.put(e.getAsString(), id);
                if (o.has("also")) for (JsonElement e : o.getAsJsonArray("also")) {
                    also.computeIfAbsent(id, k -> new HashSet<>()).add(ResourceLocation.parse(e.getAsString()));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad station file {}: {}", file, ex.getMessage());
            }
        });
        ExileCore.LOGGER.info("Exile Core: {} stations; {} recipe, {} prefix, {} output tag, {} food tier and {} mod assignments",
                stations.size(), byRecipe.size(), byPrefix.size(), byOutputTag.size(), byFoodTier.size(), byMod.size());
    }

    /** Every station a file defines (for the recipe viewer). */
    public java.util.Collection<Station> stations() { return java.util.List.copyOf(stations.values()); }

    public Station station(ResourceLocation id) {
        Station s = stations.get(id);
        return s != null ? s : STUMP_FALLBACK;
    }

    /** The station a recipe belongs to, and whether a file names it (rather than it falling to the default). */
    public Assignment assign(RecipeHolder<?> holder, HolderLookup.Provider registries) {
        ResourceLocation id = holder.id();
        ResourceLocation s = byRecipe.get(id);
        if (s != null) return new Assignment(s, true);
        String text = id.toString();
        for (Map.Entry<String, ResourceLocation> e : byPrefix) if (text.startsWith(e.getKey())) return new Assignment(e.getValue(), true);
        ItemStack out = holder.value().getResultItem(registries);
        if (!out.isEmpty()) for (Map.Entry<TagKey<Item>, ResourceLocation> e : byOutputTag) {
            if (out.is(e.getKey())) return new Assignment(e.getValue(), true);
        }
        if (!out.isEmpty() && !byFoodTier.isEmpty()) {
            FoodTable.Entry row = FoodTable.INSTANCE.entry(out.getItem());
            s = row == null ? null : byFoodTier.get(row.food().tier());
            if (s != null) return new Assignment(s, true);
        }
        s = byMod.get(id.getNamespace());
        return bigEnough(holder, s != null ? new Assignment(s, true) : new Assignment(fallback, false));
    }

    /**
     * A recipe's size marks its tier (design: The grid): one too big for the station it fell to goes to the smallest
     * general station that fits it (workbench 4x4, engineering bench 5x5, grand assembly table 6x6). A recipe id or
     * prefix naming a station keeps it there, as does a mod or tag station whose own grid is big enough.
     */
    private static Assignment bigEnough(RecipeHolder<?> holder, Assignment a) {
        int ring = ring(holder.value());
        if (ring <= StationKind.capOf(a.station())) return a;
        StationKind k = StationKind.forRing(ring);
        return k == null ? a : new Assignment(k.id(), true);
    }

    /** The side of the smallest square grid a recipe needs: a shaped recipe's longer side, else its ingredients' square. */
    public static int ring(net.minecraft.world.item.crafting.Recipe<?> recipe) {
        if (recipe instanceof net.minecraft.world.item.crafting.ShapedRecipe shaped) return Math.max(shaped.getWidth(), shaped.getHeight());
        int n = 0;
        for (Ingredient i : recipe.getIngredients()) if (!i.isEmpty()) n++;
        int side = 1;
        while (side * side < n) side++;
        return side;
    }

    /**
     * Results that craft although the progression hides them ({@code #c:hidden_from_recipe_viewers}); empty unless a
     * pack file fills it.
     */
    public static final TagKey<Item> CRAFTS_WHILE_HIDDEN =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "crafts_while_hidden"));

    /**
     * Whether a recipe crafts at this station ({@link #HAND} for your own grid). A hidden result (a cut, hidden or merged
     * row, {@link com.cybersicilian.exile_core.progress.CutItems}) crafts nowhere, so a recipe kept live only as another
     * mod's template (Macaw's oak looks, copied by Every Compat, #615) gives nothing when its shape is laid blind.
     */
    public boolean allows(ResourceLocation station, RecipeHolder<?> holder, HolderLookup.Provider registries) {
        ItemStack out = holder.value().getResultItem(registries);
        if (com.cybersicilian.exile_core.progress.CutItems.cut(out) && !out.is(CRAFTS_WHILE_HIDDEN)) return false;
        Assignment a = assign(holder, registries);
        if (a.station().equals(station) || a.station().equals(HAND)) return true;
        if (alsoMakes(station, a.station())) return true;
        return station.equals(HAND) && !a.named() && ingredients(holder) == 1;
    }

    /** Other stations whose recipes this station accepts, as declared by the active pack. */
    public boolean alsoMakes(ResourceLocation station, ResourceLocation assigned) {
        return also.getOrDefault(station, Set.of()).contains(assigned);
    }

    /** Whether the recipe is this station's own (not just one it can also do), so it wins a tie on the same items. */
    public boolean owns(ResourceLocation station, RecipeHolder<?> holder, HolderLookup.Provider registries) {
        return assign(holder, registries).station().equals(station);
    }

    /**
     * The recipe your own grid makes from what is in it, given vanilla's first match: a recipe named for
     * {@link #HAND} wins; otherwise the first match the hand may make. Empty when vanilla found none or none is yours.
     */
    public Optional<RecipeHolder<CraftingRecipe>> forOwnGrid(
            Optional<RecipeHolder<CraftingRecipe>> found,
            Level level, CraftingInput input) {
        return found.isEmpty() ? found : forOwnGrid(level, input);
    }

    /** A hand grid with no prior match needs just one search. Rank all matches, including ties, as usual. */
    public Optional<RecipeHolder<CraftingRecipe>> forOwnGrid(Level level, CraftingInput input) {
        if (input.isEmpty()) return Optional.empty();
        if (level instanceof net.minecraft.server.level.ServerLevel server && server.getServer().isSameThread()) {
            return Optional.ofNullable(RecipeRack.HAND_GRIDS.match(level, HAND, input));
        }
        return Optional.ofNullable(pick(HAND, level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level),
                level.registryAccess()));
    }

    /**
     * The one recipe a station makes from the items laid on it, of every recipe that matches them (SPECIFIC): one
     * the station may make, its own before one it can also do, then the most specific (whose ingredients accept the
     * fewest items), then the lowest id. Vanilla takes the first match in the recipe manager's order, so two recipes
     * that accept the same items left one of them unmakeable at random; ranked this way a narrow recipe (acacia logs
     * to an acacia beam) always wins on its own items and the broad one (any log) still makes from the rest. Recipes
     * that accept exactly the same items still clash: tools/progression/check_duplicate_recipes.py finds those.
     */
    @Nullable
    public RecipeHolder<CraftingRecipe> pick(ResourceLocation station, List<RecipeHolder<CraftingRecipe>> matches,
                                             HolderLookup.Provider registries) {
        RecipeHolder<CraftingRecipe> best = null;
        boolean bestOwned = false;
        int bestSpec = 0;
        for (RecipeHolder<CraftingRecipe> h : matches) {
            if (!allows(station, h, registries)) continue;
            boolean owned = owns(station, h, registries);
            int spec = specificity(h);
            boolean better = best == null || (owned != bestOwned ? owned
                    : spec != bestSpec ? spec < bestSpec : h.id().compareTo(best.id()) < 0);
            if (better) {
                best = h;
                bestOwned = owned;
                bestSpec = spec;
            }
        }
        return best;
    }

    /** How many items a recipe's ingredients accept, summed: the lower, the more specific. Cached per recipe id. */
    public int specificity(RecipeHolder<?> holder) {
        return specificity.computeIfAbsent(holder.id(), id -> {
            int n = 0;
            for (Ingredient i : holder.value().getIngredients()) if (!i.isEmpty()) n += i.getItems().length;
            return n;
        });
    }

    private final Map<ResourceLocation, Integer> specificity = new java.util.concurrent.ConcurrentHashMap<>();

    public static int ingredients(RecipeHolder<?> holder) {
        int n = 0;
        for (Ingredient i : holder.value().getIngredients()) if (!i.isEmpty()) n++;
        return n;
    }
}
