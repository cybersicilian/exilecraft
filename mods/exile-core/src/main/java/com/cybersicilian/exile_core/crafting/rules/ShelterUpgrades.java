package com.cybersicilian.exile_core.crafting.rules;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.function.UnaryOperator;
import net.neoforged.fml.ModList;

/**
 * Upgrade the vanilla bills before recipe decoding so the stump, automation and recipe book agree.
 * Match the actual plank rectangles, including pack woods. Leave dyes, metal doors, conversions,
 * special serializers and recipes already using a base alone.
 */
public final class ShelterUpgrades {
    private ShelterUpgrades() {}

    /** Select once per reload. Reuse the removal pass and only copy recipes whose ingredients change. */
    public static UnaryOperator<JsonElement> forPack() {
        ModList mods = ModList.get();
        if (!mods.isLoaded("exile_tinkers") || !mods.isLoaded("exile_wilderness")) return UnaryOperator.identity();
        boolean beds = mods.isLoaded("meadow") && mods.isLoaded("twilightforest");
        return json -> upgrade(json, beds);
    }

    private static String text(JsonElement value) {
        return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
    }

    private static boolean planks(JsonElement value) {
        if (value == null || !value.isJsonObject()) return false;
        JsonObject ingredient = value.getAsJsonObject();
        return text(ingredient.get("item")).endsWith("_planks")
                || text(ingredient.get("tag")).equals("minecraft:planks")
                || text(ingredient.get("tag")).equals("aether:planks_crafting");
    }

    private static String solidRow(JsonElement element, int width) {
        String row = text(element).strip();
        return row.length() == width && row.equals(row.substring(0, 1).repeat(width)) ? row : "";
    }

    static JsonElement upgrade(JsonElement source, boolean beds) {
        if (!source.isJsonObject()) return source;
        JsonObject recipe = source.getAsJsonObject();
        if (!"minecraft:crafting_shaped".equals(text(recipe.get("type")))
                || !(recipe.get("pattern") instanceof JsonArray rows)
                || !(recipe.get("key") instanceof JsonObject key)
                || !(recipe.get("result") instanceof JsonObject result)) return source;
        String output = text(result.get("id"));
        boolean door = output.endsWith("_door") && rows.size() == 3 && key.size() == 1;
        boolean bed = beds && output.endsWith("_bed") && rows.size() == 2 && key.size() == 2;
        if (!door && !bed) return source;

        int width = door ? 2 : 3;
        String bottom = solidRow(rows.get(rows.size() - 1), width);
        if (bottom.isEmpty() || !planks(key.get(bottom.substring(0, 1)))) return source;
        String top = solidRow(rows.get(0), width);
        if (top.isEmpty() || (door && (!top.equals(bottom) || !top.equals(solidRow(rows.get(1), width))))) return source;
        if (bed && top.equals(bottom)) return source;

        JsonObject changed = recipe.deepCopy();
        JsonObject ingredients = changed.getAsJsonObject("key");
        String symbol = !key.has("@") ? "@" : !key.has("+") ? "+" : "=";
        JsonObject base = new JsonObject();
        base.addProperty("item", door ? "exile_core:wattle_door" : "meadow:straw_bed");
        ingredients.add(symbol, base);
        JsonArray pattern = new JsonArray();
        pattern.add(top);
        if (door) pattern.add(symbol + bottom.charAt(1));
        pattern.add(door ? bottom : bottom.charAt(0) + symbol + bottom.charAt(2));
        changed.add("pattern", pattern);
        changed.getAsJsonObject("result").addProperty("count", 1);
        return changed;
    }
}
