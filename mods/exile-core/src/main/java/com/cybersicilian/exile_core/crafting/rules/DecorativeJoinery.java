package com.cybersicilian.exile_core.crafting.rules;

import static com.cybersicilian.exile_core.crafting.rules.FittedRecipes.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

/** Keep each variant's pattern and inserts. Oak templates also supply Every Compat with its species layouts. */
final class DecorativeJoinery {
    private DecorativeJoinery() {}

    static JsonObject bridge(JsonObject r) {
        return fasten(r, 6, text(r.get("group")).equals("stone_stairs") ? "minecraft:clay_ball" : PEG);
    }

    static JsonObject fit(JsonObject r, String out, JsonObject key, String metalFastener) {
        List<String> inputs = key.entrySet().stream().map(e -> id(e.getValue())).toList();
        if (out.endsWith("_railing")) {
            for (var entry : key.entrySet())
                if (id(entry.getValue()).endsWith("_slab")) return fitted(r, entry.getValue(), 4, "PP", "SS", "JJ");
        }
        if (inputs.contains(PEG) || inputs.contains(FRAME) || inputs.contains(HINGE)) return null;
        if (out.endsWith("_trapdoor")) {
            if (inputs.stream().anyMatch(i -> i.endsWith("_trapdoor"))) return null;
            return fasten(r, 1, HINGE, FRAME, HINGE);
        }
        if (out.endsWith("_gate")) {
            if (inputs.stream().anyMatch(i -> i.endsWith("_gate"))) return null;
            boolean metal = inputs.stream().anyMatch(i -> i.endsWith("_metal_fence") || i.endsWith(":iron_bars")
                    || i.startsWith("#c:ingots/"));
            return metal ? fasten(r, 1, "minecraft:copper_ingot", "minecraft:lever")
                    : fasten(r, 1, HINGE, PEG, HINGE);
        }
        if (out.endsWith("_fence")) {
            if (inputs.stream().anyMatch(i -> i.endsWith("_fence"))) return null;
            if (inputs.stream().anyMatch(i -> i.startsWith("#c:ingots/")))
                return fasten(r, 4, "minecraft:copper_ingot");
            if (inputs.stream().anyMatch(i -> i.contains("nether_brick")))
                return fasten(r, 6, "minecraft:clay_ball");
            // Thread metal mesh, wiring and sheet to their posts with the same stock as the brackets.
            if (inputs.stream().anyMatch(i -> i.startsWith("#c:plates/") || i.startsWith("#c:wires/")
                    || i.endsWith("_metal_sheet"))) return fasten(r, 4, metalFastener, metalFastener);
            return fasten(r, 4, PEG, PEG);
        }
        if (out.endsWith("_plank_wall") && inputs.stream().noneMatch(i -> i.endsWith("_wall")))
            return fasten(r, 4, PEG, PEG);
        if (out.endsWith("_wall") && (out.startsWith("mcwfences:") || out.startsWith("everycomp:")))
            return fasten(r, 6, "minecraft:clay_ball");
        if (out.endsWith("_stairs") && (out.startsWith("mcwstairs:") || out.startsWith("everycomp:")))
            return fasten(r, 4, FRAME, PEG, PEG);
        if ((out.endsWith("_railing") || out.endsWith("_banister")) &&
                inputs.stream().noneMatch(i -> i.endsWith("_fence") || i.endsWith("_railing")))
            return fasten(r, 4, PEG, PEG);
        return null;
    }

    /** Fill unused cells first. Never displace or discard an ingredient from a full grid. */
    static JsonObject fasten(JsonObject source, int limit, String... parts) {
        JsonObject r = source.deepCopy(), key = r.getAsJsonObject("key");
        List<StringBuilder> rows = new ArrayList<>();
        for (JsonElement row : r.getAsJsonArray("pattern")) {
            if (text(row).length() > 3) return null;
            rows.add(new StringBuilder((text(row) + "   ").substring(0, 3)));
        }
        if (rows.size() > 3) return null;
        while (rows.size() < 3) rows.add(new StringBuilder("   "));
        int n = 0;
        for (StringBuilder row : rows) {
            for (int c = 0; c < row.length() && n < parts.length; c++) {
                if (row.charAt(c) != ' ') continue;
                String symbol = String.valueOf((char) ('a' + n));
                while (key.has(symbol)) symbol = String.valueOf((char) (symbol.charAt(0) + 1));
                key.add(symbol, ingredient(parts[n++]));
                row.setCharAt(c, symbol.charAt(0));
            }
        }
        if (n != parts.length) return null;
        JsonArray pattern = new JsonArray();
        rows.forEach(row -> pattern.add(row.toString()));
        r.add("pattern", pattern);
        JsonObject stack = r.getAsJsonObject("result");
        if (stack.has("count") && stack.get("count").getAsInt() > limit) stack.addProperty("count", limit);
        return r;
    }
}
