package com.cybersicilian.exile_core.crafting.rules;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Fit a bronze screw at the bottom of the drawer face. Keep the wood species, chest and Resonium slots. */
final class DrawerFittings {
    private DrawerFittings() {}

    static JsonElement fit(JsonElement recipe) {
        if (!(recipe instanceof JsonObject source)
                || !(source.get("pattern") instanceof JsonArray rows) || rows.size() != 3
                || !(source.get("key") instanceof JsonObject keys)) return recipe;
        String result = FittedRecipes.id(source.get("result"));
        if (!(result.startsWith("storagedrawers:") || result.startsWith("everycomp:sd/"))
                || !result.matches(".*_(full|half)_drawers_[124]")) return recipe;
        String bottom = FittedRecipes.text(rows.get(2));
        if (bottom.length() != 3 || keys.has("S")) return recipe;
        // The single and double drawers have timber at the lower left. The four-way has it in the middle.
        int corner = result.endsWith("_4") ? 1 : 0;
        String wood = FittedRecipes.id(keys.get(bottom.substring(corner, corner + 1)));
        if (!wood.endsWith("_planks") && !wood.endsWith("_slab")) return recipe;
        JsonObject fitted = source.deepCopy();
        fitted.getAsJsonObject("key").add("S", FittedRecipes.ingredient("exile_core:bronze_screw"));
        fitted.getAsJsonArray("pattern").set(2, new com.google.gson.JsonPrimitive(
                bottom.substring(0, corner) + "S" + bottom.substring(corner + 1)));
        return fitted;
    }
}
