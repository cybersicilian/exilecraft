package com.cybersicilian.exile_core.crafting.rules;

import static com.cybersicilian.exile_core.crafting.rules.FittedRecipes.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;

/** Fit loaded building sets by their products and ingredients. Run after ID cuts, before recipe parsing.
 * Work from actual recipes so generated wood sets get the same treatment as the vanilla set. */
public final class ConstructionRecipes {
    private ConstructionRecipes() {}

    private static boolean grid(String type) {
        return type.equals(SHAPED) || type.equals("immersiveengineering:shaped_fluid");
    }

    private static final String SHAPED = "minecraft:crafting_shaped", STONE = "minecraft:stonecutting";
    private static final Set<String> TIMBER = Set.of("minecraft:bamboo_mosaic", "framedblocks:framed_cube",
            "mowziesmobs:painted_acacia", // A plank, despite the missing suffix. Chiselling it carves a bowl.
            "botania:dreamwood", "botania:livingwood", "botania:stripped_dreamwood", "botania:stripped_livingwood");
    private static final Set<String> LOOSE = Set.of("minecraft:cobblestone", "minecraft:mossy_cobblestone",
            "minecraft:cobbled_deepslate", "minecraft:blackstone");

    private static boolean timber(String material) {
        // The provider groups both clay-bearing roofs with stone stairs.
        if (material.contains("petrified_wood") || material.equals("hearth_and_timber:terracotta_shingles")
                || material.equals("hearth_and_timber:patchwork_shingles")) return false;
        return material.endsWith("_planks") || material.endsWith("_plank") || material.endsWith("_boards")
                || material.endsWith("_log") || material.endsWith("_wood") || TIMBER.contains(material)
                || material.equals("createdieselgenerators:chip_wood_block")
                || material.startsWith("immersiveengineering:treated_wood_")
                || (material.startsWith("hearth_and_timber:") && material.endsWith("_shingles"));
    }

    private static String output(JsonObject r) {
        if (r.has("result")) return id(r.get("result"));
        if (r.get("results") instanceof JsonArray a && a.size() == 1) return id(a.get(0));
        return id(r.get("output"));
    }

    // Normalize only the role for matching. The provider still owns the actual item and recipe IDs.
    private static String role(String out) {
        if (out.startsWith("immersiveengineering:stairs_")) return out + "_stairs";
        if (out.startsWith("immersiveengineering:slab_")) return out + "_slab";
        if (out.startsWith("neovitae:dungeon_")) return out.replaceFirst("_(stairs|slab|wall|gate)_(c|d|st|v)$", "_$2_$1");
        if (out.endsWith("_stairs_left") || out.endsWith("_stairs_right")) return out + "_stairs";
        if (out.endsWith("_stair")) return out + "s";
        if (out.equals("nuclearscience:radiationshieldingtrapdoor")) return out + "_trapdoor";
        return out;
    }

    private static boolean part(String out) {
        return out.endsWith("_stairs") || out.endsWith("_slab") || out.endsWith("_wall")
                || out.endsWith("_fence") || out.endsWith("_fence_gate") || out.endsWith("_trapdoor")
                || out.endsWith("_railing") || out.endsWith("_banister")
                || (out.endsWith("_gate") && (out.startsWith("mcwfences:") || out.startsWith("everycomp:")
                    || out.startsWith("neovitae:dungeon_") || out.equals("supplementaries:gold_gate")));
    }

    private static boolean log(String item) {
        return item.endsWith("_log") || item.endsWith("_stem");
    }

    private static boolean rods(String item) {
        return item.equals("minecraft:stick") || item.equals("#c:rods/wooden") || item.equals("#c:rods/wood");
    }

    private static String pattern(JsonObject r) {
        StringBuilder rows = new StringBuilder();
        for (JsonElement row : r.getAsJsonArray("pattern")) {
            String s = text(row).strip();
            if (!s.isEmpty()) rows.append(s).append('/');
        }
        return rows.toString();
    }

    private static String slabOf(String out) {
        if (out.startsWith("immersiveengineering:stairs_")) return out.replace(":stairs_", ":slab_");
        if (out.startsWith("neovitae:dungeon_")) return out.replaceFirst("_(stairs|wall|gate)", "_slab");
        return out.substring(0, out.lastIndexOf('_') + 1) + "slab";
    }

    private record Route<K>(K key, JsonObject source, String out, String type) {}

    public static <K> void apply(Map<K, JsonElement> recipes, Function<String, K> key,
                                  Predicate<String> present, boolean create) {
        List<Route<K>> routes = new ArrayList<>();
        Set<String> known = new HashSet<>();
        for (var entry : recipes.entrySet()) {
            if (!(entry.getValue() instanceof JsonObject r)) continue;
            String out = output(r);
            if (!part(role(out)) || !present.test(out)) continue;
            String type = text(r.get("type"));
            if (grid(type) || type.equals(STONE)) known.add(out);
            routes.add(new Route<>(entry.getKey(), r, out, type));
        }
        Predicate<String> has = known::contains;
        // In a reduced set without the screw supplier, rivet the metal panels with iron nuggets.
        String metalFastener = present.test("satiscraftory:screws") ? SCREWS : "minecraft:iron_nugget";
        Set<String> made = new HashSet<>();
        Map<String, JsonObject> powered = new TreeMap<>();
        for (var route : routes) {
            if (route.type.equals("minecraft:crafting_shapeless")
                    && route.source.get("ingredients") instanceof JsonArray items && !items.isEmpty()) {
                if (route.out.endsWith("_trapdoor") && items.size() == 2 && items.get(0).equals(items.get(1))
                        && id(items.get(0)).endsWith("_window")) {
                    recipes.put(route.key, fitted(route.source, items.get(0), 1, "CP", "LP"));
                    made.add(route.out);
                }
                if (route.out.endsWith("_slab") && items.size() == 3 && items.get(0).equals(items.get(1))
                        && items.get(0).equals(items.get(2)) && !part(id(items.get(0)))) {
                    recipes.put(route.key, cut(route.source, 2, CHISEL, items.get(0)));
                    made.add(route.out);
                }
                continue;
            }
            if (!grid(route.type)) continue;
            JsonObject r = route.source;
            if (!(r.get("key") instanceof JsonObject ingredients) || ingredients.size() == 0
                    || !(r.get("pattern") instanceof JsonArray)) continue;
            JsonObject changed = shape(r, route.out, ingredients, has, powered, metalFastener);
            if (changed == null) {
                if (route.out.endsWith("_catwalk_stairs")) made.add(route.out);
                continue;
            }
            recipes.put(route.key, changed);
            made.add(route.out);
        }

        for (var route : routes) {
            String out = route.out;
            if (route.type.equals(STONE)) {
                // Keep dressed stone slabs. A stonecutter must not replace the saw for wooden slabs.
                if (role(out).endsWith("_slab") && !powered.containsKey(out)) continue;
                if (out.endsWith("nagastone_stairs_left") && id(route.source.get("ingredient")).endsWith("_stairs_right"))
                    continue; // The hand route makes left stairs. Cut the dressed piece to turn it either way.
                if (made.contains(out)) {
                    recipes.remove(route.key);
                    continue;
                }
                JsonObject r = stoneOnly(route.source, out, has);
                if (r != null) recipes.put(route.key, r);
            } else if (route.type.equals("minecraft:crafting_shapeless") && made.contains(out)
                    && route.source.get("ingredients") instanceof JsonArray inputs && inputs.size() == 1
                    && id(inputs.get(0)).endsWith("_post")) {
                recipes.remove(route.key);
            } else if (create && route.type.equals("create:cutting") && powered.containsKey(out)) {
                // A single saw profile, or an assembly if cutting alone would skip a second material.
                recipes.remove(route.key);
            } else if (made.contains(out) && route.type.equals("woodworks:sawmill")) {
                recipes.remove(route.key);
            }
        }
        if (create) powered.forEach((out, r) -> {
            String process = text(r.get("type")).equals("create:cutting") ? "saw" : "assembly";
            recipes.put(key.apply("exile_core:joinery/" + process + "/" + out.replace(':', '/')), r);
        });
    }

    private static JsonObject shape(JsonObject r, String out, JsonObject ingredients, Predicate<String> has,
                                    Map<String, JsonObject> powered, String metalFastener) {
        JsonElement stock = ingredients.entrySet().iterator().next().getValue();
        if (stock instanceof JsonArray single && single.size() == 1) stock = single.get(0);
        String material = stock instanceof JsonArray alternatives && !alternatives.isEmpty()
                ? id(alternatives.get(0)) : id(stock);
        String rows = pattern(r);
        String kind = role(out);
        if (out.endsWith("nagastone_stairs_right")) {
            String left = out.replace("_right", "_left");
            if (has.test(left)) {
                JsonObject turn = r.deepCopy();
                turn.addProperty("type", STONE);
                turn.remove("pattern");
                turn.remove("key");
                turn.add("ingredient", ingredient(left));
                turn.add("result", result(out, 1));
                return turn;
            }
        }
        if (out.endsWith("_bridge_stair")) return DecorativeJoinery.bridge(r);
        if (out.equals("tfmg:rebar_stairs")) return fitted(r, stock, 3, " P", "PP", "CC");
        if ((out.startsWith("mcwstairs:") || out.startsWith("everycomp:mws/")) && out.endsWith("_stairs")) {
            // Macaw's Compact uses six stripped logs, even when Moonlight wraps the stock.
            // A saw can profile one log. Mixed treads and risers need both kinds in the crafter.
            JsonObject hand = DecorativeJoinery.fit(r, out, ingredients, metalFastener);
            if (hand != null && ingredients.entrySet().stream().allMatch(e -> log(id(e.getValue())))) {
                if (ingredients.size() == 1) powered.putIfAbsent(out, sawing(r, stock, 1));
                if (ingredients.size() == 2) powered.putIfAbsent(out, mechanical(r.deepCopy()));
            }
            return hand;
        }
        if (ingredients.size() == 1 && !material.isEmpty()) {
            boolean wood = timber(material);
            boolean stair = kind.endsWith("_stairs") && rows.matches("./../.../|.../.././");
            boolean slab = kind.endsWith("_slab") && rows.matches(".../");
            if ((stair || slab) && !part(material)) {
                if (wood) {
                    if (stair && out.endsWith("_vertical_stairs"))
                        return fitted(r, stock, 4, "PJF", " PJ", "  P");
                    if (!material.startsWith("#") || material.endsWith("_planks"))
                        powered.putIfAbsent(out, sawing(r, stock, stair ? 1 : 2));
                    return stair ? fitted(r, stock, 4, "  P", " PJ", "PJF") : cut(r, 4, SAW, stock, stock);
                }
                if (slab) return cut(r, 2, CHISEL, stock);
                String half = slabOf(out);
                return has.test(half) ? cut(r, 4, CHISEL, stock, stock, ingredient(half), ingredient(half))
                        : cut(r, 4, CHISEL, stock, stock, stock);
            }
            if (kind.endsWith("_wall") && rows.matches(".../.../") && !part(material)) {
                String half = slabOf(out);
                JsonElement cap = has.test(half) ? ingredient(half) : stock;
                if (LOOSE.contains(material))
                    return cut(r, 6, CHISEL, stock, stock, stock, stock, cap, cap);
                return cut(r, 6, CHISEL, stock, stock, stock, stock, cap, cap, ingredient("minecraft:clay_ball"));
            }
            if (kind.endsWith("_trapdoor") && !material.endsWith("_trapdoor") && rows.matches(".../.../|../../")) {
                if (material.endsWith("_ingot") || material.contains("ingots/") || material.endsWith("_sheet"))
                    return fitted(r, stock, 1, "CPP", "LPP");
                return fitted(r, stock, 1, "HP", "FP", "H ");
            }
            if (out.endsWith("_railing") && material.endsWith("_balcony"))
                return fitted(r, stock, 4, "PP", "SS", "JJ");
        }

        if (ingredients.size() == 2) {
            JsonElement board = null;
            boolean stick = false;
            for (var entry : ingredients.entrySet()) {
                if (rods(id(entry.getValue()))) stick = true;
                else board = entry.getValue();
            }
            if (stick && board != null) {
                if (out.endsWith("_fence") && rows.matches(".../.../") && timber(id(board))) {
                    powered.putIfAbsent(out, sawing(r, board, 1));
                    return fitted(r, board, 4, "SPS", "J J", "SPS");
                }
                if (out.endsWith("_fence_gate") && rows.matches(".../.../") && timber(id(board)))
                    return fitted(r, board, 1, "HPJ", "HFP");
                // A species can have both a banister and a railing. Keep the same six pieces
                // and turn the assembly so a mirrored input can never pick the other profile.
                if (out.endsWith("_banister")) return fitted(r, board, 4, "PSJ", "PSJ");
                if (out.endsWith("_railing")) return fitted(r, board, 4, "PP", "SS", "JJ");
            }
        }
        JsonObject hand = DecorativeJoinery.fit(r, out, ingredients, metalFastener);
        if (hand != null && out.endsWith("_fence") && SHAPED.equals(text(r.get("type")))
                && hand.getAsJsonObject("key").entrySet().stream()
                        .map(e -> id(e.getValue())).anyMatch(i -> i.equals(PEG) || i.equals(metalFastener))) {
            // The jig seats the joints. Preserve every post, rail, wire and bar, and the fitted batch cap.
            JsonObject grid = mechanical(r.deepCopy());
            grid.add("result", hand.get("result").deepCopy());
            powered.putIfAbsent(out, grid);
        }
        return hand;
    }

    /** Some providers only ship stonecutting. Cut the matching slab first, then dress a batch.
     * The unique slab matters: many finishes share a single raw stone. */
    private static JsonObject stoneOnly(JsonObject r, String out, Predicate<String> has) {
        JsonElement raw = r.get("ingredient");
        if (raw == null) return null;
        if (out.equals("stoneworks:polished_calcite_wall")) {
            // Quark owns the polished block in this pack. Keep calcite from the provider's alternatives.
            JsonElement block = raw;
            return cut(r, 6, CHISEL, block, block, block, block, block, block, ingredient("minecraft:clay_ball"));
        }
        if (out.startsWith("mcwstairs:")) {
            String base = out.substring(out.indexOf(':') + 1);
            if (out.endsWith("_stairs")) {
                String kind = base.substring(0, base.length() - "_stairs".length());
                if (!kind.contains("_")) return null;
                String from = "minecraft:" + kind.substring(0, kind.lastIndexOf('_')) + "_stairs";
                if (has.test(from)) {
                    JsonObject copy = r.deepCopy();
                    copy.add("ingredient", ingredient(from));
                    copy.add("result", result(out, 1));
                    return copy;
                }
            }
            if (out.endsWith("_railing"))
                return cut(r, 4, CHISEL, raw, raw, ingredient("minecraft:iron_bars"));
        }
        String slab = slabOf(out);
        if (has.test(slab)) {
            JsonElement s = ingredient(slab);
            if (role(out).endsWith("_stairs")) return cut(r, 4, CHISEL, s, s, s, s, s, s);
            if (role(out).endsWith("_gate") && out.startsWith("neovitae:"))
                return fitted(r, s, 1, "CPP", "LPP", "CPP");
            if (role(out).endsWith("_wall")) return cut(r, 4, CHISEL, s, s, s, s, s, s, ingredient("minecraft:clay_ball"));
        }
        return null;
    }
}
