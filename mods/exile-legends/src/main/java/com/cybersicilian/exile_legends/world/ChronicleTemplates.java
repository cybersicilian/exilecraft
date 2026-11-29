package com.cybersicilian.exile_legends.world;

import com.cybersicilian.exile_legends.chronicle.Chronicle;
import com.cybersicilian.exile_legends.chronicle.ChronicleText;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Chronicle line templates from data/&lt;ns&gt;/legends/chronicle/*.json: each file is an object of kind to template,
 * merged across namespaces, so any mod or data pack can add kinds.
 */
public final class ChronicleTemplates extends SimpleJsonResourceReloadListener {
    public static final ChronicleTemplates INSTANCE = new ChronicleTemplates();
    private volatile Map<String, String> templates = Map.of();

    private ChronicleTemplates() {
        super(new com.google.gson.Gson(), "legends/chronicle");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, String> next = new HashMap<>();
        files.values().forEach(json -> {
            if (!json.isJsonObject()) return;
            JsonObject o = json.getAsJsonObject();
            o.entrySet().forEach(en -> next.put(en.getKey(), en.getValue().getAsString()));
        });
        templates = Map.copyOf(next);
    }

    public Map<String, String> templates() {
        return templates;
    }

    public String render(Chronicle.Entry e) {
        return ChronicleText.render(e, templates);
    }
}
