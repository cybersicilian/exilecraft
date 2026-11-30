package com.cybersicilian.exile_legends.storied;

import com.cybersicilian.exile_legends.ExileLegends;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The earned-name word lists, from data/&lt;ns&gt;/legends/naming/storied.json (only files named {@code storied};
 * other naming files in that folder belong to other features):
 * <pre>{ "signatures": { "exile_frontier:tolling_ring": "Bellbreaker" }, "materials": { "iron": "Iron" },
 *   "deed_words": ["bane", "mourn"], "default_material": "Old" }</pre>
 * Files from every namespace merge, so a data pack can add words.
 */
public final class StoriedNames extends SimpleJsonResourceReloadListener {
    public static final StoriedNames INSTANCE = new StoriedNames();
    private volatile StoryNaming.Table table = StoryNaming.Table.EMPTY;

    private StoriedNames() {
        super(new Gson(), "legends/naming");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<StoryNaming.Table> parts = new ArrayList<>();
        files.forEach((file, json) -> {
            if (!file.getPath().equals("storied")) return;
            try {
                JsonObject o = json.getAsJsonObject();
                parts.add(new StoryNaming.Table(strings(o, "signatures"), strings(o, "materials"),
                        o.has("deed_words") ? o.getAsJsonArray("deed_words").asList().stream()
                                .map(JsonElement::getAsString).toList() : List.of(),
                        o.has("default_material") ? o.get("default_material").getAsString() : null));
            } catch (RuntimeException ex) {
                ExileLegends.LOG.error("Bad storied naming file {}: {}", file, ex.getMessage());
            }
        });
        table = parts.isEmpty() ? StoryNaming.Table.EMPTY : StoryNaming.merge(parts);
    }

    private static Map<String, String> strings(JsonObject o, String key) {
        Map<String, String> out = new HashMap<>();
        if (o.has(key)) o.getAsJsonObject(key).entrySet().forEach(e -> out.put(e.getKey(), e.getValue().getAsString()));
        return out;
    }

    public StoryNaming.Table table() {
        return table;
    }
}
