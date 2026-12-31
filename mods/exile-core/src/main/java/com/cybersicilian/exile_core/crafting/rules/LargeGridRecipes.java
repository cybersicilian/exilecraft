package com.cybersicilian.exile_core.crafting.rules;

import com.cybersicilian.exile.rules.CraftGrid;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/** Create counterparts for expanded hand grids, including recipes outside big_recipes.py. */
public final class LargeGridRecipes {
    private static final String PREFIX = "exile_core:mechanical/";

    private LargeGridRecipes() {}

    public static String poweredId(String hand) {
        // Preserve the accessory generator's existing IDs and saved recipe references.
        if (hand.startsWith("exile_core:gadget/") || hand.startsWith("exile_core:trinket/"))
            return PREFIX + hand.substring("exile_core:".length());
        return PREFIX + hand.replace(':', '/');
    }

    /** The original recipe teaches the pattern and earns the first run on either route. */
    public static String handId(String powered) {
        if (!powered.startsWith(PREFIX)) return powered;
        String path = powered.substring(PREFIX.length());
        if (path.startsWith("gadget/") || path.startsWith("trinket/")) return "exile_core:" + path;
        int slash = path.indexOf('/');
        return slash <= 0 ? powered : path.substring(0, slash) + ":" + path.substring(slash + 1);
    }

    /** Run after stock adjustments. Keep authored counterparts, including deliberate disabling conditions. */
    public static <K> void apply(Map<K, JsonElement> recipes, Function<String, K> key, Predicate<String> removed) {
        Map<K, JsonElement> additions = new HashMap<>();
        for (var entry : recipes.entrySet()) {
            if (!(entry.getValue() instanceof JsonObject hand)
                    || !"exile_core:shaped".equals(FittedRecipes.text(hand.get("type")))
                    || !(hand.get("pattern") instanceof JsonArray rows) || rows.isEmpty()) continue;
            int ring = Math.max(rows.size(), FittedRecipes.text(rows.get(0)).length());
            if (ring <= CraftGrid.HAND_MAX || ring > CraftGrid.MAX) continue;
            String id = poweredId(entry.getKey().toString());
            K target = key.apply(id);
            if (recipes.containsKey(target) || removed.test(id)) continue;
            JsonObject powered = FittedRecipes.mechanical(hand.deepCopy());
            powered.addProperty("accept_mirrored", true);
            powered.addProperty("show_notification", false);
            additions.put(target, powered);
        }
        recipes.putAll(additions);
    }
}
