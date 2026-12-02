package com.cybersicilian.exile_core.world.decor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;

/**
 * A building style's decor, as data: each role (chair, lamp, rug, roof...) names the blocks that may fill it, with
 * weights. Ids may carry {@code {var}} templates ({@code handcrafted:{wood}_chair}), filled from the palette's own
 * {@code vars} and then the builder's overrides, so one palette serves every wood. Entries marked {@code fallback}
 * are used only when no other entry's block is installed, so a dev run without the decor mods still builds.
 *
 * <p>Plain Java (Gson only), so the tests run without Minecraft. Which blocks the pack keeps is checked offline by
 * {@code tools/decor/check_decor_palettes.py} against the progression ledger, not at run time (#602).
 *
 * <pre>{"vars": {"wood": "spruce"},
 *  "roles": {"chair": ["handcrafted:{wood}_chair", {"block": "candlelight:{wood}_chair", "weight": 2},
 *                      {"block": "minecraft:{wood}_stairs", "fallback": true}]}}</pre>
 */
public record DecorPalette(Map<String, String> vars, Map<String, List<Entry>> roles) {

    /** One block a role may use: its id template, weight, whether it's a fallback, and literal state properties. */
    public record Entry(String block, int weight, boolean fallback, Map<String, String> state) {
    }

    /** A resolved pick: a concrete block id and the state properties to set on it. */
    public record Choice(String block, Map<String, String> state) {
    }

    public static DecorPalette parse(JsonObject json) {
        Map<String, String> vars = new LinkedHashMap<>();
        if (json.has("vars")) {
            json.getAsJsonObject("vars").entrySet().forEach(e -> vars.put(e.getKey(), e.getValue().getAsString()));
        }
        Map<String, List<Entry>> roles = new LinkedHashMap<>();
        json.getAsJsonObject("roles").entrySet().forEach(e -> {
            List<Entry> entries = new ArrayList<>();
            for (JsonElement el : e.getValue().getAsJsonArray()) {
                entries.add(entry(el));
            }
            roles.put(e.getKey(), List.copyOf(entries));
        });
        return new DecorPalette(Map.copyOf(vars), Map.copyOf(roles));
    }

    private static Entry entry(JsonElement el) {
        if (el.isJsonPrimitive()) {
            return new Entry(el.getAsString(), 1, false, Map.of());
        }
        JsonObject o = el.getAsJsonObject();
        Map<String, String> state = new LinkedHashMap<>();
        if (o.has("state")) {
            o.getAsJsonObject("state").entrySet().forEach(s -> state.put(s.getKey(), s.getValue().getAsString()));
        }
        return new Entry(o.get("block").getAsString(), o.has("weight") ? o.get("weight").getAsInt() : 1,
                o.has("fallback") && o.get("fallback").getAsBoolean(), Map.copyOf(state));
    }

    /** {@code {var}} templates filled from the palette's vars, then the overrides (which win). */
    public String fill(String template, Map<String, String> overrides) {
        String out = template;
        for (Map.Entry<String, String> v : overrides.entrySet()) {
            out = out.replace("{" + v.getKey() + "}", v.getValue());
        }
        for (Map.Entry<String, String> v : vars.entrySet()) {
            out = out.replace("{" + v.getKey() + "}", v.getValue());
        }
        return out;
    }

    /**
     * Picks a block for a role: weighted among the non-fallback entries whose block is available, else the first
     * available fallback, else null (an unknown role, or nothing installed). {@code rnd} maps a bound to [0, bound).
     */
    public Choice pick(String role, Map<String, String> overrides, Predicate<String> available, IntUnaryOperator rnd) {
        List<Entry> entries = roles.get(role);
        if (entries == null) {
            return null;
        }
        List<Choice> picks = new ArrayList<>();
        List<Integer> weights = new ArrayList<>();
        int total = 0;
        Choice fallback = null;
        for (Entry e : entries) {
            String id = fill(e.block(), overrides);
            if (!available.test(id)) {
                continue;
            }
            Choice c = new Choice(id, e.state());
            if (e.fallback()) {
                if (fallback == null) {
                    fallback = c;
                }
                continue;
            }
            if (e.weight() > 0) {
                picks.add(c);
                weights.add(e.weight());
                total += e.weight();
            }
        }
        if (total == 0) {
            return fallback;
        }
        int r = rnd.applyAsInt(total);
        for (int i = 0; i < picks.size(); i++) {
            r -= weights.get(i);
            if (r < 0) {
                return picks.get(i);
            }
        }
        return picks.get(picks.size() - 1);
    }
}
