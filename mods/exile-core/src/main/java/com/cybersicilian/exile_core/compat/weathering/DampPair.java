package com.cybersicilian.exile_core.compat.weathering;

import com.cybersicilian.exile.rules.DampExposure.Material;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** Read only the pack generator's single-outcome replacements. Cracking is heat-driven. */
record DampPair(Material material, List<String> owners, String to) {
    /** A shared result cannot tell us which original material to restore. */
    static <T> Map<T, T> uniqueReverse(Map<T, T> forward) {
        var reverse = new HashMap<T, T>();
        var shared = new HashSet<T>();
        forward.forEach((from, to) -> {
            if (reverse.putIfAbsent(to, from) != null) shared.add(to);
        });
        shared.forEach(reverse::remove);
        return reverse;
    }

    static DampPair read(String path, JsonElement json) {
        Material kind = switch (path.split("/", 2)[0]) {
            case "moss" -> Material.MASONRY;
            case "rust" -> Material.IRON;
            case "age" -> Material.THATCH;
            default -> null;
        };
        if (kind == null || !json.isJsonObject()) return null;
        JsonObject def = json.getAsJsonObject();
        if (!def.has("target_self") || !def.get("target_self").getAsBoolean()) return null;
        var owners = def.getAsJsonArray("owners");
        JsonElement face = one(def, "growth_for_face");
        if (owners == null || owners.isEmpty() || face == null || !face.isJsonObject()) return null;
        JsonElement growth = one(face.getAsJsonObject(), "growth");
        if (growth == null || !growth.isJsonObject()) return null;
        JsonObject data = growth.getAsJsonObject().getAsJsonObject("data");
        if (data == null || !data.has("block")) return null;
        JsonObject block = data.getAsJsonObject("block");
        if (!block.has("Name") || block.has("Properties")) return null;
        return new DampPair(kind, owners.asList().stream().map(JsonElement::getAsString).toList(), block.get("Name").getAsString());
    }

    private static JsonElement one(JsonObject obj, String key) {
        var items = obj.getAsJsonArray(key);
        return items != null && items.size() == 1 ? items.get(0) : null;
    }
}
