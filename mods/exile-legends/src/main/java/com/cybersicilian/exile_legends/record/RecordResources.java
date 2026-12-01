package com.cybersicilian.exile_legends.record;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The Record's data: the structure-to-slot table from data/&lt;ns&gt;/legends/record/*.json. Names come from Exile
 * Core's peoples (docs/naming.md).
 */
public final class RecordResources {
    private RecordResources() {}

    public static final Sites SITES = new Sites();

    public static final class Sites extends SimpleJsonResourceReloadListener {
        private volatile Map<FoundingRecord.SiteKind, List<String>> table = Map.of();

        private Sites() { super(new Gson(), "legends/record"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            Map<FoundingRecord.SiteKind, List<String>> next = new EnumMap<>(FoundingRecord.SiteKind.class);
            files.values().forEach(json -> {
                if (!json.isJsonObject()) return;
                json.getAsJsonObject().entrySet().forEach(en -> {
                    FoundingRecord.SiteKind kind = FoundingRecord.SiteKind.byId(en.getKey());
                    if (kind == null || kind == FoundingRecord.SiteKind.FOUNDRY || !en.getValue().isJsonArray()) return;
                    for (JsonElement s : en.getValue().getAsJsonArray()) next.computeIfAbsent(kind, k -> new ArrayList<>()).add(s.getAsString());
                });
            });
            table = Map.copyOf(next);
        }

        /** Slot kind to structure ids and #tags. */
        public Map<FoundingRecord.SiteKind, List<String>> table() { return table; }
    }
}
