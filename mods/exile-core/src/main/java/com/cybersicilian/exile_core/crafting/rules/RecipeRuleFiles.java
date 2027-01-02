package com.cybersicilian.exile_core.crafting.rules;

import com.cybersicilian.exile.rules.recipes.RecipeRules;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

/**
 * Reads the recipe rule files, {@code data/<any namespace>/exile/recipe_rules/**.json}, from the server's data
 * ({@link RecipeRules} says what each list means). A data pack overrides a file at the same path, as with any data. The
 * recipe manager reads them at the start of every recipe load (see {@code mixin.RecipeManagerRulesMixin}); the last
 * load's rules and counts stay readable for tests and commands.
 */
@EventBusSubscriber(modid = "exile_core")
public final class RecipeRuleFiles {
    public static final String DIR = "exile/recipe_rules";
    private static final Logger LOGGER = LogUtils.getLogger();

    /** What the last recipe load did. */
    public record Stats(RecipeRules rules, int files, int removedById, int removedParsed) {
        static final Stats NONE = new Stats(RecipeRules.NONE, 0, 0, 0);
    }

    private static volatile Stats last = Stats.NONE;

    private RecipeRuleFiles() {}

    public static Stats last() { return last; }

    /** Every rule file in {@code resources}, merged. A file that doesn't parse is logged and skipped. */
    public static Stats load(ResourceManager resources) {
        Map<ResourceLocation, Resource> found = resources.listResources(DIR, id -> id.getPath().endsWith(".json"));
        List<RecipeRules.Spec> specs = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Resource> e : found.entrySet()) {
            try (Reader reader = e.getValue().openAsReader()) {
                JsonObject rule = JsonParser.parseReader(reader).getAsJsonObject();
                if (rule.has("requires_mod") && !ModList.get().isLoaded(rule.get("requires_mod").getAsString())) continue;
                specs.add(spec(rule));
            } catch (Exception ex) {
                LOGGER.error("Exile recipe rules: skipping {}: {}", e.getKey(), ex.toString());
            }
        }
        Stats stats = new Stats(RecipeRules.of(specs), specs.size(), 0, 0);
        last = stats;
        return stats;
    }

    /** Records how many recipes the load removed before parsing. */
    public static void removedById(int removed) {
        Stats s = last;
        last = new Stats(s.rules(), s.files(), removed, 0);
    }

    /** Records how many it removed after parsing, and logs the load's totals. */
    public static void removedParsed(int removed) {
        Stats s = last;
        last = new Stats(s.rules(), s.files(), s.removedById(), removed);
        LOGGER.info("Exile recipe rules: {} files ({}); removed {} recipes by id and {} by type or output",
                s.files(), s.rules().describe(), s.removedById(), removed);
    }

    /** Recipe listeners can generate new entries after RecipeManager.apply, including on reload. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onStarted(ServerStartedEvent event) {
        enforce(event.getServer());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onReload(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) enforce(event.getPlayerList().getServer());
    }

    private static void enforce(MinecraftServer server) {
        var manager = server.getRecipeManager();
        var recipes = manager.getRecipes();
        var kept = new ArrayList<RecipeHolder<?>>(recipes.size());
        var rules = last.rules();
        for (var holder : recipes) {
            if (!removed(rules, holder, server.registryAccess())) kept.add(holder);
        }
        if (kept.size() != recipes.size()) {
            LOGGER.info("Exile recipe rules: removed {} late recipes", recipes.size() - kept.size());
            manager.replaceRecipes(kept);
        }
    }

    public static boolean removed(RecipeRules rules, RecipeHolder<?> holder, HolderLookup.Provider registries) {
        String id = holder.id().toString();
        if (rules.removesById(id)) return true;
        if (!rules.hasParsedRules()) return false;
        var recipe = holder.value();
        var type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
        String output = null;
        try {
            var stack = recipe.getResultItem(registries);
            if (!stack.isEmpty()) output = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        } catch (RuntimeException ignored) {
            // Dynamic recipes can lack a result until a real input is supplied.
        }
        return rules.removesParsed(id, type == null ? null : type.toString(), output);
    }

    static RecipeRules.Spec spec(JsonObject o) {
        return new RecipeRules.Spec(strings(o, "remove"), strings(o, "keep"), strings(o, "remove_types"),
                strings(o, "remove_outputs"));
    }

    private static List<String> strings(JsonObject o, String key) {
        if (!o.has(key)) return List.of();
        JsonArray a = o.getAsJsonArray(key);
        List<String> out = new ArrayList<>(a.size());
        for (JsonElement e : a) out.add(e.getAsString());
        return out;
    }
}
