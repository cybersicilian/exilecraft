package com.cybersicilian.exile_legends.record;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The Record's data: name parts from data/&lt;ns&gt;/legends/names/*.json (lists merged by key across files) and the
 * structure-to-slot table from data/&lt;ns&gt;/legends/record/*.json.
 */
public final class RecordResources {
    private RecordResources() {}

    public static final Names NAMES = new Names();
    public static final Sites SITES = new Sites();

    public static final class Names extends SimpleJsonResourceReloadListener {
        private volatile NameParts parts = NameParts.DEFAULTS;

        private Names() { super(new Gson(), "legends/names"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            List<List<String>> lists = new ArrayList<>();
            String[] keys = {"given_start", "given_end", "family_start", "family_end", "place_start", "place_end"};
            for (int i = 0; i < keys.length; i++) lists.add(new ArrayList<>());
            files.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(en -> {   // sorted: same parts, same names
                if (!en.getValue().isJsonObject()) return;
                JsonObject o = en.getValue().getAsJsonObject();
                for (int i = 0; i < keys.length; i++) {
                    if (o.has(keys[i]) && o.get(keys[i]).isJsonArray()) {
                        for (JsonElement s : o.getAsJsonArray(keys[i])) lists.get(i).add(s.getAsString());
                    }
                }
            });
            parts = new NameParts(lists.get(0), lists.get(1), lists.get(2), lists.get(3), lists.get(4), lists.get(5)).orDefaults();
        }

        public NameParts parts() { return parts; }
    }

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
