package com.cybersicilian.exile_core.crafting.rules;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Recipe shapes for one batch. Keep the provider's conditions, book group and result components. */
final class FittedRecipes {
    static final String PEG = "exile_core:wooden_peg", FRAME = "exile_core:wooden_frame",
            HINGE = "exile_core:rope_hinge", SCREWS = "#c:screws";
    static final String SAW = "#exile_core:tools/saws", CHISEL = "#exile_core:tools/chisels";
    // A wall needs a joint. Unfired pots and glass moulds still need actual clay.
    static final String MORTAR = "#exile_core:mortar", CLAY = "#exile_core:pottery/clay";
    private FittedRecipes() {}

    static String metalFastener(boolean hasScrews) {
        return hasScrews ? SCREWS : "minecraft:iron_nugget";
    }

    static boolean metalStock(String id) {
        return id.endsWith("_ingot") || id.startsWith("#c:ingots/") || id.startsWith("#c:plates/")
                || id.endsWith("_sheet") || id.endsWith("_plate") || id.endsWith(":iron_bars");
    }

    static String text(JsonElement e) {
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? e.getAsString() : "";
    }

    static String id(JsonElement e) {
        if (!(e instanceof JsonObject o)) return text(e);
        // Moonlight describes a species substitution around the original slot. Match its role
        // here. The recipe builders keep the entire JSON ingredient, including the target wood.
        if (text(o.get("type")).equals("moonlight:block_type_swap")) return id(o.get("ingredient"));
        if (o.has("item")) return text(o.get("item"));
        if (o.has("tag")) return "#" + text(o.get("tag"));
        return text(o.get("id"));
    }

    static JsonObject ingredient(String item) {
        JsonObject o = new JsonObject();
        if (item.startsWith("#")) o.addProperty("tag", item.substring(1));
        else o.addProperty("item", item);
        return o;
    }

    static JsonObject result(String out, int count) {
        JsonObject stack = new JsonObject();
        stack.addProperty("id", out);
        stack.addProperty("count", count);
        return stack;
    }

    static JsonObject recipe(JsonObject source, String type, int count) {
        JsonObject r = new JsonObject();
        for (String k : new String[]{"neoforge:conditions", "fabric:load_conditions", "group", "show_notification"})
            if (source.has(k)) r.add(k, source.get(k));
        r.addProperty("type", type);
        r.addProperty("category", "building");
        JsonElement old = source.get("result");
        JsonObject stack = old instanceof JsonObject o ? o.deepCopy() : result(id(old), count);
        stack.addProperty("count", count);
        r.add("result", stack);
        return r;
    }

    static JsonObject fitted(JsonObject source, JsonElement stock, int count, String... rows) {
        JsonObject r = recipe(source, "minecraft:crafting_shaped", count), key = new JsonObject();
        JsonArray pattern = new JsonArray();
        for (String row : rows) {
            pattern.add(row);
            for (char c : row.toCharArray()) {
                if (c == ' ' || key.has(String.valueOf(c))) continue;
                key.add(String.valueOf(c), switch (c) {
                    case 'P' -> stock;
                    case 'J' -> ingredient(PEG);
                    case 'F' -> ingredient(FRAME);
                    case 'H' -> ingredient(HINGE);
                    case 'S' -> ingredient("#c:rods/wooden");
                    case 'C' -> ingredient("minecraft:copper_ingot");
                    case 'M' -> ingredient(MORTAR);
                    case 'L' -> ingredient("minecraft:lever");
                    default -> throw new IllegalArgumentException("Unknown joinery symbol " + c);
                });
            }
        }
        r.add("pattern", pattern);
        r.add("key", key);
        return r;
    }

    static JsonObject metalLeaf(JsonObject source, JsonElement stock, String fastener, String... rows) {
        JsonObject leaf = fitted(source, stock, 1, rows);
        leaf.getAsJsonObject("key").add("C", ingredient(fastener));
        return leaf;
    }

    static JsonObject cut(JsonObject source, int count, String tool, JsonElement... materials) {
        JsonObject r = recipe(source, "exile_core:tool_shapeless", count);
        JsonArray items = new JsonArray();
        for (JsonElement m : materials) items.add(m);
        items.add(ingredient(tool));
        r.add("ingredients", items);
        return r;
    }

    /** The caller owns this grid. Copy a provider recipe first if the hand route still needs it. */
    static JsonObject mechanical(JsonObject grid) {
        grid.addProperty("type", "create:mechanical_crafting");
        grid.addProperty("accept_mirrored", false);
        return grid;
    }

    static JsonObject sawing(JsonObject source, JsonElement stock, int count) {
        JsonObject r = recipe(source, "create:cutting", count);
        r.remove("group");
        r.remove("category");
        r.remove("show_notification");
        r.addProperty("processing_time", 50);
        JsonArray inputs = new JsonArray(), outputs = new JsonArray();
        inputs.add(stock);
        outputs.add(r.remove("result"));
        r.add("ingredients", inputs);
        r.add("results", outputs);
        return r;
    }
}
