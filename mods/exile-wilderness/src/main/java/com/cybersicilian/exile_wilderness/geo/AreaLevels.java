package com.cybersicilian.exile_wilderness.geo;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;

/**
 * The character levels each ring's regions are meant for (Ian, 2 Dec 2026: "Areas should have recommended levels"),
 * from {@code ring_levels} in the geography data. They inform; nothing is closed to anyone.
 */
public record AreaLevels(Map<String, Band> rings) {
    public static final AreaLevels NONE = new AreaLevels(Map.of());

    /** From one character level to another, both included. */
    public record Band(int from, int to) {
        public Band {
            if (from < 1 || to < from) throw new IllegalArgumentException("levels " + from + " to " + to);
        }

        public String text() { return "levels " + from + " to " + to; }
    }

    public static AreaLevels parse(JsonObject o) {
        if (o == null) return NONE;
        Map<String, Band> rings = new HashMap<>();
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            if (e.getKey().startsWith("_")) continue;
            JsonArray a = e.getValue().getAsJsonArray();
            rings.put(e.getKey(), new Band(a.get(0).getAsInt(), a.get(1).getAsInt()));
        }
        return new AreaLevels(Map.copyOf(rings));
    }

    /** The band of a ring, {@code default}'s for one not listed, or null when there is none. */
    public Band of(String ring) {
        Band b = rings.get(ring);
        return b != null ? b : rings.get("default");
    }
}
