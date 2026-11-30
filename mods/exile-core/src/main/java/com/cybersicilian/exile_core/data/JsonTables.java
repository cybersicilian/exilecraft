package com.cybersicilian.exile_core.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.util.GsonHelper;

/** Small helpers shared by the data table loaders. */
final class JsonTables {
    private JsonTables() {}

    static double num(JsonObject o, String key, double fallback) {
        return o.has(key) ? GsonHelper.getAsDouble(o, key) : fallback;
    }

    /**
     * The skills an entry trains: {@code "skill": "mining"} or {@code "skill": ["foraging", "alchemy"]} (an action may
     * train several distinct skills, Ian 2026-11-29), else {@code fallback}. Each is resolved with
     * {@link com.cybersicilian.exile.rules.Skill#named}, so a niche skill's table need not have loaded yet.
     */
    static java.util.List<com.cybersicilian.exile.rules.Skill> skills(JsonObject o, String fallback) {
        JsonElement e = o.get("skill");
        java.util.List<com.cybersicilian.exile.rules.Skill> out = new java.util.ArrayList<>();
        if (e == null || e.isJsonNull()) {
            if (fallback != null) out.add(com.cybersicilian.exile.rules.Skill.named(fallback));
        } else if (e.isJsonArray()) {
            for (JsonElement x : e.getAsJsonArray()) {
                com.cybersicilian.exile.rules.Skill s = com.cybersicilian.exile.rules.Skill.named(x.getAsString());
                if (!out.contains(s)) out.add(s);
            }
        } else {
            out.add(com.cybersicilian.exile.rules.Skill.named(e.getAsString()));
        }
        if (out.isEmpty()) throw new IllegalArgumentException("no skill");
        return java.util.List.copyOf(out);
    }

    /** A key is a registry id ("minecraft:stone") or a tag ("#minecraft:logs"). */
    static boolean isTag(String key) { return key.startsWith("#"); }
}
