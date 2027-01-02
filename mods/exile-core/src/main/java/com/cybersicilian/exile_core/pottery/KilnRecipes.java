package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import com.cybersicilian.exile_core.smelting.ThermalRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;

/**
 * What a kiln fires and what a blast furnace smelts, now that the furnace is cut (docs/progression/vanilla-rework.md,
 * sections 1 and 2). A kiln reads the pottery table ({@code exile/kiln_firing}) first, then any
 * {@code exile_core:firing} recipe the rules ({@code data/<ns>/exile/kiln/*.json}) don't refuse, so every mod's
 * glass, brick and dye recipes keep a home. Refused, each to its one route:
 * <ul>
 *   <li>metal work: an input with a {@code exile_core:blast} recipe, or one matching {@code metal} (ores and raw
 *       metals), goes to the blast furnace ({@link #metal});</li>
 *   <li>food, in or out, goes to the campfire and the kitchen;</li>
 *   <li>anything matching {@code refuse} (logs: the charcoal pit).</li>
 * </ul>
 * Rows or outputs matching {@code built_only} (glazes) fire only in a built kiln. Matchers are an id, a {@code #tag}
 * or an id with one {@code *} ({@code minecraft:*_glazed_terracotta}). Recipes are synced, so the client can ask too.
 */
public final class KilnRecipes extends SimpleJsonResourceReloadListener {
    public static final KilnRecipes LISTENER = new KilnRecipes();

    /** A firing from smelting: the pit's ticks are the recipe's cook time times this, within the bounds. */
    private static final int TICKS_PER_COOK_TICK = 40, MIN_TICKS = 2000, MAX_TICKS = 16000;

    private static volatile List<String> metal = List.of("#c:ores", "#c:raw_materials");
    private static volatile List<String> refuse = List.of("#minecraft:logs");
    private static volatile List<String> builtOnly = List.of("minecraft:*_glazed_terracotta", "exile_core:firebricks");

    private KilnRecipes() {
        super(new Gson(), "exile/kiln");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<String> m = new ArrayList<>(), r = new ArrayList<>(), b = new ArrayList<>();
        for (JsonElement el : new TreeMap<>(files).values()) {
            JsonObject o = el.getAsJsonObject();
            add(o, "metal", m);
            add(o, "refuse", r);
            add(o, "built_only", b);
        }
        metal = List.copyOf(m);
        refuse = List.copyOf(r);
        builtOnly = List.copyOf(b);
        ExileCore.LOGGER.info("Kiln rules: {} metal, {} refused, {} built-only matchers", m.size(), r.size(), b.size());
    }

    private static void add(JsonObject o, String key, List<String> into) {
        if (o.has(key)) for (JsonElement e : GsonHelper.getAsJsonArray(o, key)) into.add(e.getAsString());
    }

    // --- kiln ------------------------------------------------------------------------------------------------

    /**
     * The firing for one piece, or null when no kiln takes it. {@code built} is a built kiln; a pit refuses
     * built-only rows.
     */
    public static PotteryTables.Firing firing(Level level, ItemStack stack, boolean built) {
        if (stack.isEmpty()) return null;
        PotteryTables.Firing table = PotteryTables.firing(stack);
        if (table != null) return built || !builtOnly(table.result()) ? table : null;
        if (level == null || metalWork(level, stack) || food(stack) || any(stack, refuse)) return null;
        Optional<RecipeHolder<ThermalRecipe>> r =
                level.getRecipeManager().getRecipeFor(ThermalRecipe.FIRING.get(), new SingleRecipeInput(stack), level);
        if (r.isEmpty()) return null;
        ItemStack out = r.get().value().getResultItem(level.registryAccess());
        if (out.isEmpty() || out.has(DataComponents.FOOD)) return null;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(out.getItem());
        if (!built && builtOnly(id)) return null;
        int ticks = Math.clamp((long) r.get().value().getCookingTime() * TICKS_PER_COOK_TICK, MIN_TICKS, MAX_TICKS);
        return new PotteryTables.Firing(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), id, out.getCount(), ticks, 0);
    }

    /** Whether a pit (or, with {@code built}, a built kiln) fires it: the client's check before it sends the use. */
    public static boolean firable(Level level, ItemStack stack, boolean built) {
        return stack.is(PotteryRegistry.FIRABLE) || firing(level, stack, built) != null;
    }

    /** Why a kiln turns an item away, for the action bar: a translation key. */
    public static String refusal(Level level, ItemStack stack, boolean built) {
        if (level != null && metalWork(level, stack)) return "exile_core.kiln.refuse.metal";
        if (food(stack)) return "exile_core.kiln.refuse.food";
        if (any(stack, refuse)) return "exile_core.kiln.refuse.logs";
        PotteryTables.Firing glaze = firing(level, stack, true);
        if (!built && glaze != null) return "exile_core.kiln.refuse.glaze";
        return "exile_core.pottery.kiln.wont_fire";
    }

    // --- blast furnace ----------------------------------------------------------------------------------------

    /** What a blast furnace makes of one item: its blasting result, else its smelting result if it is metal work. */
    public static ItemStack metal(Level level, ItemStack stack) {
        if (level == null || stack.isEmpty()) return ItemStack.EMPTY;
        SingleRecipeInput in = new SingleRecipeInput(stack);
        Optional<? extends RecipeHolder<? extends AbstractCookingRecipe>> r =
                level.getRecipeManager().getRecipeFor(ThermalRecipe.BLAST.get(), in, level);
        if (r.isEmpty() && any(stack, metal)) r = level.getRecipeManager().getRecipeFor(ThermalRecipe.FIRING.get(), in, level);
        return r.map(h -> h.value().getResultItem(level.registryAccess()).copy()).orElse(ItemStack.EMPTY);
    }

    private static boolean metalWork(Level level, ItemStack stack) {
        if (any(stack, metal)) return true;
        return level.getRecipeManager().getRecipeFor(ThermalRecipe.BLAST.get(), new SingleRecipeInput(stack), level).isPresent();
    }

    private static boolean food(ItemStack stack) {
        return stack.has(DataComponents.FOOD);
    }

    public static boolean builtOnly(ResourceLocation result) {
        for (String m : builtOnly) if (idMatches(result, m)) return true;
        return false;
    }

    private static boolean any(ItemStack stack, List<String> matchers) {
        for (String m : matchers) {
            if (m.startsWith("#") ? PotteryTables.matches(stack, m) : idMatches(BuiltInRegistries.ITEM.getKey(stack.getItem()), m)) return true;
        }
        return false;
    }

    /** An id, or an id with one {@code *}; tags aren't matched against bare ids. */
    static boolean idMatches(ResourceLocation id, String m) {
        if (m.startsWith("#")) {
            var item = BuiltInRegistries.ITEM.get(id);
            return PotteryTables.matches(new ItemStack(item), m);
        }
        String s = id.toString();
        int star = m.indexOf('*');
        if (star < 0) return s.equals(m);
        return s.length() >= m.length() - 1 && s.startsWith(m.substring(0, star)) && s.endsWith(m.substring(star + 1));
    }
}
