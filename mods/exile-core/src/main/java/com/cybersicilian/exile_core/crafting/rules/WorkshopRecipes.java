package com.cybersicilian.exile_core.crafting.rules;

import static com.cybersicilian.exile_core.crafting.rules.FittedRecipes.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/** Compile the provider's surviving recipes into hand and powered batches at data reload.
 * Match products and stock, never assume a mod's recipe path names its product. */
public final class WorkshopRecipes {
    private WorkshopRecipes() {}

    private static final String GRID = "minecraft:crafting_shaped";
    private static final String LOOSE = "minecraft:crafting_shapeless";
    private static final String CUT = "minecraft:stonecutting";

    public static <K> void apply(Map<K, JsonElement> recipes, Function<String, K> key,
                                 Predicate<String> present, boolean create) {
        Map<K, JsonElement> machines = new HashMap<>();
        var it = recipes.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            if (!(entry.getValue() instanceof JsonObject source)) continue;
            String type = text(source.get("type"));
            String out = id(source.get("result"));
            if (out.isEmpty() || out.startsWith("#")) continue;
            // Woodworks' table has no drive. Its log shortcuts skip both joint and mounting.
            if (type.equals("woodworks:sawmill") && (out.endsWith("_ladder") || out.endsWith("_sign")
                    || out.endsWith("_pressure_plate"))) {
                it.remove();
                continue;
            }
            if (!type.equals(GRID) && !type.equals(LOOSE) && !type.equals(CUT)) continue;
            if (!present.test(out)) continue;
            Batch b = new Batch(source, out, type);
            if (b.stock.isEmpty()) continue;
            if (!Fabrication.fit(b) && !Household.fit(b) && !WorkshopParts.fit(b)) continue;
            if (b.unsupported) continue;
            if (b.hand == null) it.remove();
            else entry.setValue(b.hand);
            if (create && b.machine != null) {
                String path = entry.getKey().toString().replace(':', '/');
                machines.put(key.apply("exile_core:workshop/" + path), b.machine);
            }
        }
        machines.forEach(recipes::putIfAbsent);
    }

    /** Digits in templates select the source materials by frequency, ties in reading order.
     * This keeps exact wood, dye, metal and tag alternatives, including generated sets.
     * Letters introduce a named fitting. A slash separates rows. */
    static final class Batch {
        final String out;
        final JsonObject source;
        final boolean shaped, stone;
        final List<JsonElement> stock;
        final List<JsonElement> parts = new ArrayList<>();
        int count;
        JsonObject hand, machine;
        String extra;
        boolean unsupported;

        Batch batch(int size) {
            count = size;
            return this;
        }

        Batch with(String material) {
            extra = material;
            return this;
        }

        Batch(JsonObject source, String out, String type) {
            this.out = out;
            this.source = source;
            shaped = type.equals(GRID);
            stone = type.equals(CUT);
            count = 1;
            if (source.get("result") instanceof JsonObject o && o.get("count") instanceof com.google.gson.JsonPrimitive n
                    && n.isNumber()) count = n.getAsInt();
            if (shaped && source.get("pattern") instanceof JsonArray rows && source.get("key") instanceof JsonObject keys) {
                for (var row : rows) for (char ch : text(row).toCharArray())
                    if (ch != ' ') parts.add(keys.get(String.valueOf(ch)));
            } else if (stone) parts.add(source.get("ingredient"));
            else if (source.get("ingredients") instanceof JsonArray inputs) inputs.forEach(parts::add);
            Map<JsonElement, Integer> frequencies = new LinkedHashMap<>();
            for (var part : parts) {
                if (part == null || part.isJsonNull()) {
                    frequencies.clear();
                    break;
                }
                frequencies.merge(part, 1, Integer::sum);
            }
            stock = new ArrayList<>(frequencies.keySet());
            stock.sort(Comparator.comparingInt(frequencies::get).reversed());
        }

        boolean shape(int materials, int pieces) {
            return stock.size() == materials && parts.size() == pieces;
        }

        String material(int i) { return i < stock.size() ? id(stock.get(i)) : ""; }
        boolean has(String item) { return stock.stream().anyMatch(s -> id(s).equals(item)); }

        private JsonElement input(char token) {
            if (token >= '0' && token <= '9') {
                int index = token - '0';
                if (index < stock.size()) return stock.get(index);
                // An addon changed its bill. Leave it alone instead of breaking the whole reload.
                unsupported = true;
                return null;
            }
            return ingredient(switch (token) {
                case 'X' -> extra;
                case 'J' -> PEG;
                case 'F' -> FRAME;
                case 'C' -> "#exile_core:cordage";
                case 'S' -> "#c:rods/wooden";
                case 'R' -> "#c:rods/iron";
                case 'I' -> "#c:ingots/iron";
                case 'N' -> "#c:nuggets/iron";
                case 'B' -> "#c:plates/iron";
                case 'G' -> "#c:glass_panes";
                case 'M' -> "minecraft:clay_ball";
                case 'A' -> "minecraft:minecart";
                case 'K' -> "create:shaft";
                case 'L' -> "#minecraft:wooden_slabs";
                default -> throw new IllegalArgumentException("Unknown material " + token);
            });
        }

        private JsonObject grid(String plan, int yield) {
            JsonObject r = recipe(source, GRID, yield);
            if (source.has("category") && shaped) r.add("category", source.get("category"));
            JsonObject keys = new JsonObject();
            JsonArray rows = new JsonArray();
            for (String row : plan.split("/")) {
                rows.add(row);
                for (char ch : row.toCharArray())
                    if (ch != ' ') keys.add(String.valueOf(ch), input(ch));
            }
            r.add("pattern", rows);
            r.add("key", keys);
            return r;
        }

        // Preserve the original economic floor on a driven crafter. A new hand recipe
        // never unlocks its cheaper counterpart in a regular crafting grid.
        boolean fit(String plan) { return pair(plan, null); }

        boolean pair(String plan, String powered) {
            hand = grid(plan, count);
            return power(powered);
        }

        boolean power(String plan) {
            if (plan == null && !shaped) return true;
            machine = plan == null ? source.deepCopy() : grid(plan, count);
            machine.addProperty("type", "create:mechanical_crafting");
            machine.addProperty("accept_mirrored", false);
            return true;
        }

        boolean bind(String fitting, String powered) {
            if (parts.size() >= 9) return false;
            hand = recipe(source, LOOSE, count);
            JsonArray items = new JsonArray();
            parts.forEach(items::add);
            items.add(ingredient(fitting));
            hand.add("ingredients", items);
            return power(powered);
        }

        boolean tool(String tool) {
            if (parts.size() >= 9) return false;
            hand = cut(source, count, tool, parts.toArray(JsonElement[]::new));
            return power(null);
        }
    }
}
