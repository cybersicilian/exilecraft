package com.cybersicilian.exile_core.crafting.rules;

import static com.cybersicilian.exile_core.crafting.rules.FittedRecipes.*;

import com.cybersicilian.exile_core.crafting.rules.WorkshopRecipes.Batch;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.function.Predicate;

/** Moonlight keeps the original slot when no child exists. Supply the actual local stock
 * for the gaps in this pack, or several woods would all craft from the same oak part. */
final class GeneratedTimber {
    private static final String DREAD = "iceandfire:dreadwood";
    private static final String CHIP = "createdieselgenerators:chip_wood";

    private GeneratedTimber() {}

    static boolean fit(Batch b, Predicate<String> present) {
        // The Vinery tree is retired. Keep the dark finishes on the same cherry stock as its furniture.
        if (b.out.equals("supplementaries:vinery/way_sign_dark_cherry") && b.shape(1, 1)
                && b.material(0).endsWith("_sign") && present.test("minecraft:cherry_sign"))
            return stain(b, "minecraft:cherry_sign");
        if (b.out.equals("everycomp:q/vinery/dark_cherry_hedge") && b.shape(2, 2)
                && b.has("vinery:dark_cherry_leaves"))
            return stain(b, "minecraft:cherry_leaves", "#minecraft:cherry_logs");
        if (b.out.endsWith("_glass_table") && b.shaped && b.shape(2, 2)
                && (b.out.startsWith("mcwfurnitures:") || b.out.startsWith("everycomp:mcfur/")))
            return glaze(b, present);
        if (!b.shaped && !b.stone && b.out.endsWith("_planks_path") && b.shape(1, 1)
                && b.count == 3 && missingSlab(b.stock.getFirst(), present)) {
            // Peg the six boards into a path. The same saw and plank alone cut sticks.
            JsonElement board = ingredient(DREAD + "_planks");
            b.hand = cut(b.source, 6, SAW, board, ingredient(PEG));
            b.machine = sawing(b.source, board, 6);
            return true;
        }
        return false;
    }

    private static boolean stain(Batch b, String... stock) {
        b.hand = recipe(b.source, "minecraft:crafting_shapeless", b.count);
        JsonArray costs = new JsonArray();
        for (String part : stock) costs.add(ingredient(part));
        costs.add(ingredient("#c:dyes/brown"));
        b.hand.add("ingredients", costs);
        return true;
    }

    private static boolean glaze(Batch b, Predicate<String> present) {
        int base = b.material(0).endsWith("_end_table") ? 0 : 1;
        if (b.count != 1 || !b.material(base).startsWith("mcwfurnitures:")
                || !b.material(base).endsWith("_end_table") || !b.material(1 - base).equals("minecraft:glass"))
            return false;
        String stem = b.out.substring(0, b.out.length() - "glass_table".length());
        String table = stem + "coffee_table", end = stem + "end_table";
        if (!present.test(table)) return false;
        // Generated end tables are disabled. Native end tables already in circulation
        // still work, without requiring hidden furniture for any of the finishes.
        JsonElement support = ingredient(table);
        if (present.test(end)) {
            JsonArray options = new JsonArray();
            options.add(support);
            options.add(ingredient(end));
            support = options;
        }
        b.with("#exile_core:seals").pair("0X/1 ", "0/1");
        for (JsonObject recipe : new JsonObject[]{b.hand, b.machine}) {
            var key = recipe.getAsJsonObject("key");
            key.add("0", b.stock.get(1 - base));
            key.add("1", support);
        }
        return true;
    }

    private static String species(JsonElement slot) {
        if (slot instanceof JsonObject o && text(o.get("type")).equals("moonlight:block_type_swap")
                && text(o.get("block_type")).equals("minecraft:wood_type"))
            return text(o.get("to"));
        return "";
    }

    private static boolean missingSlab(JsonElement slot, Predicate<String> present) {
        return species(slot).equals(DREAD) && id(slot).equals("minecraft:oak_slab")
                && !present.test(DREAD + "_slab") && !present.test(DREAD + "_planks_slab")
                && present.test(DREAD + "_planks");
    }

    /** Finish both grids after the layout rules have read the original profile.
     * Pickets and glazed hatches already exist in both woods and have their own recipes. */
    static JsonElement complete(JsonElement value, Predicate<String> present) {
        if (!(value instanceof JsonObject source) || !(source.get("key") instanceof JsonObject keys)
                || !(source.get("pattern") instanceof JsonArray)) return value;
        String type = text(source.get("type"));
        boolean powered = type.equals("create:mechanical_crafting");
        if (!powered && !type.equals("minecraft:crafting_shaped")) return value;
        JsonObject copy = null;
        for (var entry : keys.entrySet()) {
            JsonElement part = entry.getValue();
            String wood = species(part);
            if (!wood.equals(DREAD) && !wood.equals(CHIP)) continue;
            String name = entry.getKey();
            if (name.length() != 1) continue;
            if (missingSlab(part, present)) {
                if (copy == null) copy = source.deepCopy();
                split(copy, name, powered);
                continue;
            }
            String path = wood.replace(':', '/');
            String profile = switch (id(part)) {
                case "minecraft:oak_fence" -> !present.test(wood + "_fence") ?
                        "everycomp:mcf/" + path + "_picket_fence" : null;
                case "minecraft:oak_trapdoor" -> !present.test(wood + "_trapdoor") ?
                        "everycomp:mct/" + path + "_glass_trapdoor" : null;
                default -> null;
            };
            if (profile == null || !present.test(profile)) continue;
            if (copy == null) copy = source.deepCopy();
            copy.getAsJsonObject("key").add(name, ingredient(profile));
        }
        return copy == null ? value : copy;
    }

    /** Cut two halves per board. Peg each pair on the bench. A driven jig needs no peg.
     * Keep every non-timber insert and distinguish the shallow drawers from full drawers. */
    private static void split(JsonObject grid, String name, boolean powered) {
        var key = grid.getAsJsonObject("key");
        key.add(name, ingredient(DREAD + "_planks"));
        char pin = 'a';
        while (key.has(String.valueOf(pin))) pin++;
        int used = 0;
        var rows = new JsonArray();
        for (var row : grid.getAsJsonArray("pattern")) {
            char[] cells = text(row).toCharArray();
            for (int i = 0; i < cells.length; i++) {
                if (cells[i] == name.charAt(0) && ++used % 2 == 0) cells[i] = powered ? ' ' : pin;
            }
            rows.add(new String(cells));
        }
        if (!powered && used >= 2) key.add(String.valueOf(pin), ingredient(PEG));
        grid.add("pattern", rows);
    }
}
