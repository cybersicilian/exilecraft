package com.cybersicilian.exile_core.crafting.rules;

import static com.cybersicilian.exile_core.crafting.rules.FittedRecipes.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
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
            // A compact provider can keep its mod ID and omit whole colour ranges.
            // Only offer the dye finish when the actual result is registered.
            if (type.startsWith("garnished:") && type.endsWith("_dye_blowing")
                    && source.get("results") instanceof JsonArray results && results.size() == 1
                    && results.get(0) instanceof JsonObject finish) {
                String item = id(finish.has("item") ? finish.get("item") : finish);
                if (!item.isEmpty() && !item.startsWith("#") && !present.test(item)) it.remove();
                continue;
            }
            if (type.equals("create:crushing") || type.equals("create:milling")) {
                var adjusted = Recovery.process(source);
                if (adjusted != source) entry.setValue(adjusted);
                continue;
            }
            String out = id(source.get("result"));
            if (type.equals(CUT) && !out.isEmpty() && Recovery.identityCut(source, out)) {
                it.remove();
                continue;
            }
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
            if (!GeneratedTimber.fit(b, present) && !Recovery.cut(b) && !Fabrication.fit(b) && !Household.fit(b)
                    && !Assembly.fit(b, present) && !WorkshopParts.fit(b)) continue;
            if (b.unsupported) continue;
            if (b.hand == null) it.remove();
            else entry.setValue(b.hand);
            if (create && b.machine != null) {
                applyPoweredYield(out, b.machine);
                String path = entry.getKey().toString().replace(':', '/');
                machines.put(key.apply("exile_core:workshop/" + path), b.machine);
            }
        }
        machines.forEach(recipes::putIfAbsent);
        recipes.replaceAll((ignored, recipe) -> GeneratedTimber.complete(recipe, present));
        if (com.cybersicilian.exile_core.storage.StorageConfig.STORAGE_11 && present.test("exile_core:bronze_screw")) {
            recipes.replaceAll((ignored, recipe) -> DrawerFittings.fit(recipe));
        }
    }

    /** Price extra output against the actual powered inputs. This includes the full grid
     * compiled from a stonecutter recipe. Leave custom batch sizes and recuts alone. */
    private static void applyPoweredYield(String out, JsonObject machine) {
        if (!(machine.get("result") instanceof JsonObject result)) return;
        if (!out.endsWith("_bars") && !out.endsWith("_pane") && !out.endsWith("_carpet")
                && !out.equals("minecraft:rail") && !out.equals("framedblocks:framed_fancy_rail")) return;
        Batch bill = new Batch(machine, out, GRID);
        String stock = bill.material(0);
        if (bill.count == 16 && out.endsWith("_bars") && bill.shape(1, 6)
                && (stock.startsWith("#c:ingots/") || stock.endsWith("_ingot") || stock.equals("create:andesite_alloy"))) {
            // Six ingots give 540 mB. Each iron bar or ordinary rail can return 30 mB.
            result.addProperty("count", 18);
        } else if (bill.count == 16 && (out.equals("minecraft:rail") || out.equals("framedblocks:framed_fancy_rail"))
                && bill.shape(2, 7) && (stock.equals("minecraft:iron_ingot") || stock.equals("#c:ingots/iron"))
                && Collections.frequency(bill.parts, bill.stock.getFirst()) == 6) {
            result.addProperty("count", 18);
        } else if (bill.count == 16 && out.endsWith("_pane") && bill.shape(1, 6) && stock.endsWith("glass")) {
            // Twenty panes recover 5,000 mB from 6,000 mB of glass. A window is already a composite.
            result.addProperty("count", 20);
        } else if (bill.count == 3 && out.endsWith("_carpet") && bill.shape(1, 2)
                && (stock.endsWith("_wool") || stock.endsWith(":linen") || stock.endsWith("_fur_block"))) {
            result.addProperty("count", 4);
        }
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

        boolean quantities(int first, int second) {
            return shape(2, first + second) && Collections.frequency(parts, stock.getFirst()) == first;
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
                case 'D' -> "#exile_core:boat_paddles";
                case 'T' -> "#exile_core:boat_fasteners";
                case 'R' -> "#c:rods/iron";
                case 'I' -> "#c:ingots/iron";
                case 'N' -> "#c:nuggets/iron";
                case 'B' -> "#c:plates/iron";
                case 'G' -> "#c:glass_panes";
                case 'M' -> CLAY;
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

        // Generate the driven recipe separately so the bench cannot claim the machine's savings.
        boolean fit(String plan) { return pair(plan, null); }

        boolean pair(String plan, String powered) {
            hand = grid(plan, count);
            return power(powered);
        }

        boolean power(String plan) {
            if (plan == null && !shaped) return true;
            machine = mechanical(plan == null ? source.deepCopy() : grid(plan, count));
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
