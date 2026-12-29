package com.cybersicilian.exile_core.multiblock.installation;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

/** Registry and recipe identities have to agree on the two sides, including during a server reload.
 * The catalogue is packaged with the mod. A pack can still override any of the actual part recipes. */
public record Installation(String name, int act, String skill, String note, String host,
                           Map<String,String> recipes, String key, int count, String part, List<String> stock,
                           String fluid, int amount, String extra, int slots, String cap, int cores, Included included) {
    /** A row paid at the bench instead of in a limited tray. A changed external bill stays intact. */
    public record Included(String item, String row) {}

    public boolean includes(String material, int total) {
        return included != null && included.item().equals(material) && total > 0
                && total == included.row().length() * count;
    }

    public static final List<Installation> ALL = read();
    private static final Map<String, Installation> BY_ITEM = index();

    private static List<Installation> read() {
        try (var input = Objects.requireNonNull(Installation.class.getResourceAsStream(
                "/assets/exile_core/installations.json"));
             var reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            return List.of(new Gson().fromJson(reader, Installation[].class));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Map<String, Installation> index() {
        Map<String, Installation> map = new HashMap<>();
        for (Installation plan : ALL) {
            if (plan.host != null) map.put(plan.host, plan);
            else for (var item : plan.recipes.values()) map.put(item, plan);
            if (plan.part != null) map.put(plan.itemId(), plan);
        }
        return Map.copyOf(map);
    }

    public static Installation find(String item) { return BY_ITEM.get(item); }

    String path() { return "installation_" + part; }
    public String itemId() { return "exile_core:" + path(); }

    public String title() {
        StringBuilder title = new StringBuilder();
        for (String word : part.split("_")) {
            if (!title.isEmpty()) title.append(' ');
            title.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return title.toString();
    }

    /** Fold a stock ingredient into a subassembly while retaining the original paid stock, batch,
     * serializer, grid, conditions and station. Never bring back an id removed by RecipeRules. */
    public static void apply(Map<ResourceLocation, JsonElement> kept) {
        for (Installation plan : ALL) {
            if (plan.recipes == null) continue;
            plan.recipes.forEach((recipe, target) -> {
                ResourceLocation id = ResourceLocation.parse(recipe);
                JsonElement original = kept.get(id);
                if (original == null || !original.isJsonObject()) return;
                JsonObject copy = original.getAsJsonObject().deepCopy();
                if (plan.fit(copy, target)) kept.put(id, copy);
            });
        }
    }

    private static String string(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : "";
    }

    boolean fit(JsonObject recipe, String target) {
        JsonElement output = recipe.get("result");
        if (output == null || !target.equals(output.isJsonObject()
                ? string(output.getAsJsonObject(), "id") : string(recipe, "result"))) return false;
        String type = string(recipe, "type");
        if ("fluid".equals(key)) {
            if (!type.equals("tconstruct:retextured_casting_basin") || !recipe.has("fluid")
                    || !recipe.get("fluid").isJsonObject()) return false;
            JsonObject liquid = recipe.getAsJsonObject("fluid");
            if (!fluid.equals(string(liquid, "tag")) || !liquid.has("amount")
                    || !liquid.get("amount").isJsonPrimitive() || !liquid.getAsJsonPrimitive("amount").isNumber()
                    || liquid.get("amount").getAsInt() >= amount) return false;
            liquid.addProperty("amount", amount);
            return true;
        }
        if ("+".equals(key)) {
            if (!type.equals("minecraft:crafting_shapeless") || !recipe.has("ingredients")
                    || !recipe.get("ingredients").isJsonArray()) return false;
            var ingredients = recipe.getAsJsonArray("ingredients");
            if (ingredients.size() != slots || slots >= 9) return false;
            var added = new JsonObject();
            added.addProperty("item", extra);
            ingredients.add(added);
            return true;
        }
        JsonObject keys;
        if ("catalyst".equals(key)) {
            if (!type.equals("draconicevolution:fusion_crafting")) return false;
            keys = recipe;
        } else {
            if (!type.equals("exile_core:shaped") && !type.equals("minecraft:crafting_shaped")
                    && !type.equals("create:mechanical_crafting")) return false;
            if (!recipe.has("key") || !recipe.get("key").isJsonObject()) return false;
            keys = recipe.getAsJsonObject("key");
        }
        if (!keys.has(key) || !keys.get(key).isJsonObject()) return false;
        var old = keys.getAsJsonObject(key);
        String ingredient = stock.getFirst();
        if (old.size() != 1 || !(ingredient.startsWith("#")
                ? ingredient.substring(1).equals(string(old, "tag"))
                : ingredient.equals(string(old, "item")))) return false;
        JsonObject replacement = new JsonObject();
        replacement.addProperty("item", itemId());
        keys.add(key, replacement);
        return true;
    }
}
