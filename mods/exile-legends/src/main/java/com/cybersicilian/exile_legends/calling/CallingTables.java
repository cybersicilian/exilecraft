package com.cybersicilian.exile_legends.calling;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The Calling's data: data/&lt;ns&gt;/legends/calling/*.json, merged. {@code "needs"} maps a craft skill to
 * {@code {"common": [...], "rare": [...]}} lines of {@code {"item": "id or #tag", "min": n, "max": n}};
 * {@code "traits"} lists {@code {"id": ..., "bases": [item ids]}}; {@code "names"} lists relic name patterns with a
 * {@code {place}} slot. Item lines naming an item not in the pack are dropped, so a list can name optional mods.
 */
public final class CallingTables extends SimpleJsonResourceReloadListener {
    public static final CallingTables INSTANCE = new CallingTables();

    private volatile Map<String, CallingRules.NeedPool> pools = Map.of();
    private volatile List<CallingRules.TraitEntry> traits = List.of();
    private volatile List<String> names = List.of();

    private CallingTables() {
        super(new com.google.gson.Gson(), "legends/calling");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, List<CallingRules.NeedEntry>> common = new HashMap<>(), rare = new HashMap<>();
        List<CallingRules.TraitEntry> t = new ArrayList<>();
        List<String> n = new ArrayList<>();
        files.values().forEach(json -> {
            if (!json.isJsonObject()) return;
            JsonObject o = json.getAsJsonObject();
            if (o.has("needs")) {
                o.getAsJsonObject("needs").entrySet().forEach(skill -> {
                    JsonObject pool = skill.getValue().getAsJsonObject();
                    lines(pool, "common", common.computeIfAbsent(skill.getKey(), k -> new ArrayList<>()));
                    lines(pool, "rare", rare.computeIfAbsent(skill.getKey(), k -> new ArrayList<>()));
                });
            }
            if (o.has("traits")) {
                o.getAsJsonArray("traits").forEach(x -> {
                    JsonObject tr = x.getAsJsonObject();
                    List<String> bases = new ArrayList<>();
                    tr.getAsJsonArray("bases").forEach(b -> {
                        if (known(b.getAsString())) bases.add(b.getAsString());
                    });
                    t.add(new CallingRules.TraitEntry(tr.get("id").getAsString(), List.copyOf(bases)));
                });
            }
            if (o.has("names")) o.getAsJsonArray("names").forEach(x -> n.add(x.getAsString()));
        });
        Map<String, CallingRules.NeedPool> next = new HashMap<>();
        for (String skill : common.keySet()) {
            next.put(skill, new CallingRules.NeedPool(List.copyOf(common.get(skill)),
                    List.copyOf(rare.getOrDefault(skill, List.of()))));
        }
        pools = Map.copyOf(next);
        traits = List.copyOf(t);
        names = List.copyOf(n);
    }

    private static void lines(JsonObject pool, String key, List<CallingRules.NeedEntry> out) {
        if (!pool.has(key)) return;
        pool.getAsJsonArray(key).forEach(x -> {
            JsonObject l = x.getAsJsonObject();
            String what = l.get("item").getAsString();
            if (!what.startsWith("#") && !known(what)) return;
            int min = l.has("min") ? l.get("min").getAsInt() : 1;
            int max = l.has("max") ? l.get("max").getAsInt() : min;
            out.add(new CallingRules.NeedEntry(what, min, Math.max(min, max)));
        });
    }

    private static boolean known(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null && BuiltInRegistries.ITEM.containsKey(rl);
    }

    public CallingRules.NeedPool pool(String skill) {
        return pools.getOrDefault(skill, new CallingRules.NeedPool(List.of(), List.of()));
    }

    public List<CallingRules.TraitEntry> traits() {
        return traits;
    }

    public List<String> names() {
        return names;
    }
}
