package com.cybersicilian.exile_core.crafting.rules;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Map;
import java.util.function.UnaryOperator;
import net.neoforged.fml.ModList;

/** Fit the pack's simple door and bed patterns during the existing recipe load, before station and viewer sync.
 * Keep the provider's material, result components and conditions. Never use the finished first-night pieces as parts. */
public final class ShelterUpgrades {
    private ShelterUpgrades() {}

    private static final Map<Character, String> PARTS = Map.of(
            'H', "exile_core:rope_hinge", 'F', "exile_core:wooden_frame", 'J', "exile_core:wooden_peg",
            'R', "exile_tinkers:rawhide_strip", 'W', "exile_core:woven_panel",
            'L', "minecraft:lever");

    public static UnaryOperator<JsonElement> forPack() {
        ModList mods = ModList.get();
        if (!mods.isLoaded("exile_tinkers") || !mods.isLoaded("exile_wilderness")) return UnaryOperator.identity();
        String fastener = FittedRecipes.metalFastener(mods.isLoaded("satiscraftory"));
        return source -> upgrade(source, fastener);
    }

    private static String text(JsonElement value) {
        return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
    }

    private static String solidRow(JsonElement element, int width) {
        String row = text(element).strip();
        return row.length() == width && row.equals(row.substring(0, 1).repeat(width)) ? row : "";
    }

    static JsonElement upgrade(JsonElement source) {
        return upgrade(source, FittedRecipes.SCREWS);
    }

    static JsonElement upgrade(JsonElement source, String fastener) {
        if (!(source instanceof JsonObject recipe) || !(recipe.get("result") instanceof JsonObject result)) return source;
        String out = text(result.get("id"));
        boolean bag = out.startsWith("camping:sleeping_bag_");
        if (!bag && !out.endsWith("_door") && !out.endsWith("_bed")) return source;
        String type = text(recipe.get("type"));
        if ((!type.equals("minecraft:crafting_shaped") && !type.equals("immersiveengineering:shaped_fluid"))
                || !(recipe.get("pattern") instanceof JsonArray rows)
                || !(recipe.get("key") instanceof JsonObject key)) return source;

        if (rows.size() == 2 && key.size() == 2 && out.endsWith("_bed")) {
            // Wool, feather blocks or local bedding over its own timber (depthrock in the Undergarden).
            String top = solidRow(rows.get(0), 3), bottom = solidRow(rows.get(1), 3);
            if (top.isEmpty() || bottom.isEmpty() || top.equals(bottom)) return source;
            return fit(recipe, key.get(top.substring(0, 1)), key.get(bottom.substring(0, 1)), "AAA", "RWR", "BFB");
        }
        if (rows.size() != 3) return source;
        String pattern = text(rows.get(0)) + "/" + text(rows.get(1)) + "/" + text(rows.get(2));
        if (bag && pattern.equals("#  /B  /B  ")) {
            return fit(recipe, key.get("#"), key.get("B"), "AWR", "BWB", "RWR");
        }
        if (!out.endsWith("_door")) return source;
        if (key.size() == 1) {
            String row = solidRow(rows.get(0), 2);
            if (row.isEmpty() || !row.equals(solidRow(rows.get(1), 2)) || !row.equals(solidRow(rows.get(2), 2))) return source;
            if (!(key.get(row.substring(0, 1)) instanceof JsonObject stock)) return source;
            String item = FittedRecipes.id(stock);
            // Metal leaves get paired screws and a lever. Other panels hang on a pegged, strapped frame.
            if (FittedRecipes.metalStock(item)) {
                JsonObject leaf = fit(recipe, stock, null, "CAA", "LAA", "CAA");
                leaf.getAsJsonObject("key").add("C", FittedRecipes.ingredient(fastener));
                return leaf;
            }
            if (item.endsWith("_door")) return source; // combining sliding panels
            return fit(recipe, stock, null, "HAJ", "FAA", "HAR");
        }
        // The oak variants left by the pack have distinct inserts. Keep their layouts distinct even mirrored.
        if ((out.startsWith("mcwdoors:") || out.startsWith("everycomp:mcd/")) && key.size() == 2) {
            JsonElement a = key.get("A"), b = key.get("B");
            if (a == null || b == null) return source;
            // Generated doors can number the glass, bars or paper before the timber.
            // Identify the panel independently of the symbol and preserve its species wrapper.
            if (!panel(a)) {
                if (!panel(b)) return source;
                JsonElement swap = a;
                a = b;
                b = swap;
                pattern = pattern.replace('A', '#').replace('B', 'A').replace('#', 'B');
            }
            return switch (pattern) {
                case "  A/ABA/AAA" -> fit(recipe, a, b, "H A", "FBA", "RAA");
                case "A/B/A" -> fit(recipe, a, b, "HAJ", "FB ", "HAR");
                case "AB/AA/AB", "AB/BB/AB", "BB/AA/AA", "BB/BB/AA" ->
                        fit(recipe, a, b, "H" + pattern.substring(0, 2), "F" + pattern.substring(3, 5),
                                "R" + pattern.substring(6));
                default -> source;
            };
        }
        return source;
    }

    private static boolean panel(JsonElement slot) {
        String stock = FittedRecipes.id(slot);
        return stock.endsWith("_planks") || stock.endsWith("_log") || stock.endsWith("_slab");
    }

    /** A and B are the original ingredients (including tags). Every other symbol names a shared part. */
    private static JsonObject fit(JsonObject source, JsonElement a, JsonElement b, String... layout) {
        if (a == null || (b == null && source.getAsJsonObject("key").size() != 1)) return source;
        JsonObject changed = source.deepCopy(), key = new JsonObject();
        JsonArray pattern = new JsonArray();
        key.add("A", a.deepCopy());
        if (b != null) key.add("B", b.deepCopy());
        for (String row : layout) {
            pattern.add(row);
            for (char symbol : row.toCharArray()) {
                String name = String.valueOf(symbol);
                if (symbol == ' ' || symbol == 'C' || key.has(name)) continue;
                JsonObject part = new JsonObject();
                part.addProperty("item", PARTS.get(symbol));
                key.add(name, part);
            }
        }
        changed.add("key", key);
        changed.add("pattern", pattern);
        changed.getAsJsonObject("result").addProperty("count", 1);
        return changed;
    }
}
