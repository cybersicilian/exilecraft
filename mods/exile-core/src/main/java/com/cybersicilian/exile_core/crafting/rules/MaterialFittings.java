package com.cybersicilian.exile_core.crafting.rules;

import static com.cybersicilian.exile_core.crafting.rules.FittedRecipes.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.regex.Pattern;

/** Resolve a material slot into ordinary, previewable recipes. Machines and hand crafting
 * see the same stack components. Keep the provider's id for the iron (baseline) version. */
public final class MaterialFittings {
    private MaterialFittings() {}

    private static final Pattern ARMOR = Pattern.compile(
            "iceandfire:(armor|dragonsteel|deathworm|tide)_[a-z_]+_(helmet|chestplate|leggings|boots)");

    private static String slot(String out) {
        if (ARMOR.matcher(out).matches()) {
            if (out.endsWith("_boots")) return "spring";
            if (out.endsWith("_leggings")) return "wire";
            return "foil";
        }
        return switch (out) {
            case "exile_core:lockpick", "monsterexpansion:taunt_shield" -> "spring";
            case "iceandfire:dragonbone_bow" -> "wire";
            case "exile_core:cloud_fly" -> "foil";
            default -> null;
        };
    }

    // Fixed stock for contacts, seals and mechanisms. These products need no per-stack state.
    private static String stock(String out) {
        return switch (out) {
            case "minecraft:tripwire_hook", "exile_core:iron_lock", "exile_legends:rat_trap",
                 "create:clutch", "create_connected:freewheel_clutch", "create_connected:centrifugal_clutch",
                 "create_connected:overstress_clutch", "create:fluid_valve",
                 "immersiveengineering:breaker_switch", "dndecor:breaker_switch" -> "#c:springs/iron";
            case "exile_core:brass_lock", "create:stockpile_switch", "tide:pocket_watch" -> "#c:springs/brass";
            case "exile_core:steel_lock", "exile_core:spirit_trap" -> "#c:springs/steel";
            case "exile_core:digester_valve", "exile_core:draught_valve" -> "#c:springs/bronze";
            case "create:redstone_contact", "light_bulb_addon_create_crafts_and__addions:light_switch",
                 "light_bulb_addon_create_crafts_and__addions:main_switch" -> "#c:springs/copper";
            case "tide:weather_radio", "beachparty:radio", "create:transmitter", "create_submarine:industrial_alarm",
                 "create_things_and_misc:brass_speaker", "immersiveengineering:connector_lv_relay" -> "#c:wires/copper";
            case "immersiveengineering:connector_mv_relay" -> "#c:wires/electrum";
            case "immersiveengineering:connector_hv_relay" -> "#c:wires/aluminum";
            case "ae2:wireless_receiver" -> "#c:wires/gold";
            case "minecraft:spyglass", "create:goggles" -> "#c:foils/copper";
            case "create_submarine:pressure_goggles" -> "#c:foils/steel";
            case "create:steam_whistle" -> "#c:foils/brass";
            case "electrodynamics:battery", "superbwarfare:battery" -> "#c:foils/tin";
            default -> null;
        };
    }

    public static <K> void apply(Map<K, JsonElement> recipes, Function<String, K> key, ToIntFunction<String> life) {
        Map<K, JsonElement> variants = new HashMap<>();
        for (var entry : recipes.entrySet()) {
            if (!(entry.getValue() instanceof JsonObject source)) continue;
            String type = text(source.get("type"));
            if (!type.equals("minecraft:crafting_shaped") && !type.equals("minecraft:crafting_shapeless")
                    && !type.equals("create:mechanical_crafting")) continue;
            String out = id(source.get("result"));
            String fixed = stock(out);
            if (fixed != null) {
                if (conversion(source)) continue;
                JsonObject copy = source.deepCopy();
                if (add(copy, fixed)) entry.setValue(copy);
                continue;
            }
            String form = slot(out);
            if (form == null) continue;
            int base = life.applyAsInt(out);
            if (base <= 0) continue;
            for (FittingMetal metal : FittingMetal.options(form)) {
                JsonObject copy = source.deepCopy();
                if (!add(copy, "#c:" + form + "s/" + metal.name())) break;
                inherit(copy, form, metal, base);
                if (metal.name().equals("iron")) entry.setValue(copy);
                else variants.put(key.apply("exile_core:fittings/" + metal.name() + "/"
                        + entry.getKey().toString().replace(':', '/')), copy);
            }
        }
        variants.forEach(recipes::putIfAbsent);
    }

    private static boolean conversion(JsonObject source) {
        if (!(source.get("ingredients") instanceof JsonArray parts)) return false;
        for (JsonElement part : parts) {
            switch (id(part)) {
                case "#create:clutches", "#create:fluid_valves", "#create:steam_whistles",
                     "create_connected:inverted_clutch" -> { return true; }
            }
        }
        return false;
    }

    private static void effect(JsonArray lore, String key, int percent) {
        JsonObject line = new JsonObject();
        line.addProperty("translate", "exile_core.fitting." + key);
        JsonArray args = new JsonArray();
        args.add((percent > 0 ? "+" : "") + percent + "%");
        line.add("with", args);
        lore.add(line.toString());
    }

    private static void inherit(JsonObject recipe, String form, FittingMetal metal, int base) {
        JsonObject stack = recipe.get("result") instanceof JsonObject o ? o : result(id(recipe.get("result")), 1);
        recipe.add("result", stack);
        JsonObject parts = stack.has("components") ? stack.getAsJsonObject("components") : new JsonObject();
        stack.add("components", parts);
        if (parts.has("minecraft:max_damage")) base = parts.get("minecraft:max_damage").getAsInt();
        int uses = Math.max(1, Math.round(base * (metal.life() / 100f)));
        parts.addProperty("minecraft:max_damage", uses);
        JsonArray lore = parts.has("minecraft:lore") ? parts.getAsJsonArray("minecraft:lore") : new JsonArray();
        JsonObject line = new JsonObject();
        line.addProperty("translate", "exile_core.fitting." + form);
        JsonArray args = new JsonArray();
        args.add(Character.toUpperCase(metal.name().charAt(0)) + metal.name().substring(1));
        args.add(Integer.toString(uses));
        line.add("with", args);
        lore.add(line.toString());
        String output = id(stack);
        switch (output) {
            case "exile_core:lockpick" -> effect(lore, "overset", metal.rebound());
            case "monsterexpansion:taunt_shield" -> effect(lore, "blocking", metal.impact());
            case "iceandfire:dragonbone_bow" -> effect(lore, "arrow", metal.bow());
            case "exile_core:cloud_fly" -> effect(lore, "draw", metal.shine());
            default -> {
                if (form.equals("spring")) effect(lore, "fall", metal.impact());
                else {
                    effect(lore, "shock", metal.conductivity());
                    effect(lore, "fire", metal.heat());
                }
            }
        }
        parts.add("minecraft:lore", lore);
        if (parts.has("minecraft:custom_data") && !parts.get("minecraft:custom_data").isJsonObject()) return;
        JsonObject data = parts.has("minecraft:custom_data")
                ? parts.getAsJsonObject("minecraft:custom_data") : new JsonObject();
        data.addProperty("exile_" + form, metal.name());
        parts.add("minecraft:custom_data", data);
    }

    /** Keep every original ingredient, including provider-specific tags and component predicates. */
    private static boolean add(JsonObject recipe, String tag) {
        if (recipe.get("ingredients") instanceof JsonArray parts) {
            if (parts.size() >= 9) return false;
            parts.add(ingredient(tag));
            return true;
        }
        if (!(recipe.get("pattern") instanceof JsonArray rows) || rows.isEmpty()
                || !(recipe.get("key") instanceof JsonObject keys)) return false;
        String mark = "F";
        while (keys.has(mark)) mark = String.valueOf((char) (mark.charAt(0) + 1));
        int width = text(rows.get(0)).length();
        if (width == 0) return false;
        for (int y = 0; y < rows.size(); y++) {
            String row = text(rows.get(y));
            if (row.contains(" ")) {
                rows.set(y, new com.google.gson.JsonPrimitive(row.replaceFirst(" ", mark)));
                keys.add(mark, ingredient(tag));
                return true;
            }
        }
        if (rows.size() < 3) rows.add(mark + " ".repeat(width - 1));
        else if (width < 3) {
            for (int y = 0; y < rows.size(); y++)
                rows.set(y, new com.google.gson.JsonPrimitive(text(rows.get(y)) + (y == 1 ? mark : " ")));
        } else return false;
        keys.add(mark, ingredient(tag));
        return true;
    }
}
