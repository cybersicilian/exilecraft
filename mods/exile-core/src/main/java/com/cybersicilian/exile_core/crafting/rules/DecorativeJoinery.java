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
        return fasten(r, 6, text(r.get("group")).equals("stone_stairs") ? MORTAR : PEG);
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
            boolean metal = inputs.stream().anyMatch(i -> i.endsWith("_metal_fence") || metalStock(i)
                    || i.startsWith("#c:wires/") || i.endsWith("_wire"));
            return metal ? fasten(r, 1, metalFastener, "minecraft:lever", metalFastener)
                    : fasten(r, 1, HINGE, PEG, HINGE);
        }
        if (out.endsWith("_fence")) {
            if (inputs.stream().anyMatch(i -> i.endsWith("_fence"))) return null;
            if (inputs.stream().anyMatch(i -> i.contains("nether_brick")))
                return fasten(r, 6, MORTAR);
            // Bars reinforce a wooden fence. They do not replace the timber joints.
            boolean metal = inputs.stream().anyMatch(i -> (metalStock(i) && !i.endsWith(":iron_bars"))
                    || i.startsWith("#c:wires/") || i.endsWith("_wire"));
            return fence(r, metal ? metalFastener : PEG);
        }
        if (out.endsWith("_plank_wall") && inputs.stream().noneMatch(i -> i.endsWith("_wall")))
            return fasten(r, 4, PEG, PEG);
        if (out.endsWith("_wall") && (out.startsWith("mcwfences:") || out.startsWith("everycomp:")))
            return fasten(r, 6, MORTAR);
        if (out.endsWith("_stairs") && (out.startsWith("mcwstairs:") || out.startsWith("everycomp:")))
            return fasten(r, 4, FRAME, PEG, PEG);
        if ((out.endsWith("_railing") || out.endsWith("_banister")) &&
                inputs.stream().noneMatch(i -> i.endsWith("_fence") || i.endsWith("_railing")))
            return fasten(r, 4, PEG, PEG);
        return null;
    }

    /** A pair of rails meets the posts at the two outside joints. Keep the provider's
     * stock in order so the powered jig can use the original pattern. */
    private static JsonObject fence(JsonObject source, String joint) {
        JsonArray pattern = source.getAsJsonArray("pattern");
        if (pattern.size() != 2 || !text(pattern.get(0)).matches("\\S{3}")
                || !text(pattern.get(1)).matches("\\S{3}"))
            return fasten(source, 4, joint, joint);
        JsonObject r = source.deepCopy();
        String symbol = addPart(r.getAsJsonObject("key"), joint);
        JsonArray fitted = new JsonArray();
        fitted.add(pattern.get(0));
        fitted.add(symbol + " " + symbol);
        fitted.add(pattern.get(1));
        return finish(r, fitted, 4);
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
                row.setCharAt(c, addPart(key, parts[n++]).charAt(0));
            }
        }
        if (n != parts.length) return null;
        JsonArray pattern = new JsonArray();
        rows.forEach(row -> pattern.add(row.toString()));
        return finish(r, pattern, limit);
    }

    private static String addPart(JsonObject key, String part) {
        char symbol = 'a';
        while (key.has(String.valueOf(symbol))) symbol++;
        key.add(String.valueOf(symbol), ingredient(part));
        return String.valueOf(symbol);
    }

    private static JsonObject finish(JsonObject r, JsonArray pattern, int limit) {
        r.add("pattern", pattern);
        JsonObject stack = r.getAsJsonObject("result");
        if (stack.has("count") && stack.get("count").getAsInt() > limit) stack.addProperty("count", limit);
        return r;
    }
}
