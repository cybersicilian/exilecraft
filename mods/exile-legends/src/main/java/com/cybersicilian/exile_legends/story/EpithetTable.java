package com.cybersicilian.exile_legends.story;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.realm.codec.Tree;
import com.cybersicilian.exile.rules.story.Epithet;
import com.cybersicilian.exile_legends.ExileLegends;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The names deeds earn, as data (docs/exile-ai.md § Player ties and epithets, #1716):
 * {@code data/<namespace>/legends/epithets/*.json}, each {@code {"rules": [...]}} of {@link Epithet.Rule} as the
 * rules' tree writes one (an epithet's key, the traits that take to it and its weight; the deeds that count and how
 * many). Files are read in order of their ids and a later rule for the same key replaces an earlier, so a pack can
 * retune one name or add its own. With no file, the rules' own table stands.
 */
public final class EpithetTable extends SimpleJsonResourceReloadListener {
    public static final EpithetTable INSTANCE = new EpithetTable();

    private List<Epithet.Rule> rules = Epithet.defaults();

    private EpithetTable() {
        super(new Gson(), "legends/epithets");
    }

    /** The table in force. */
    public List<Epithet.Rule> rules() { return rules; }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, Epithet.Rule> byKey = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> file : new TreeMap<>(files).entrySet()) {
            try {
                Object tree = Json.parse(file.getValue().toString());
                Object list = tree instanceof Map<?, ?> m ? m.get("rules") : null;
                if (!(list instanceof List<?> all)) throw new IllegalArgumentException("no \"rules\" list");
                for (Object one : all) {
                    Epithet.Rule r = (Epithet.Rule) Tree.decode(one, Epithet.Rule.class);
                    byKey.remove(r.epithet().key());
                    byKey.put(r.epithet().key(), r);
                }
            } catch (RuntimeException ex) {
                ExileLegends.LOG.warn("Ignoring the epithet table {}: {}", file.getKey(), ex.getMessage());
            }
        }
        rules = byKey.isEmpty() ? Epithet.defaults() : List.copyOf(new ArrayList<>(byKey.values()));
        ExileLegends.LOG.info("Epithets: {} rules from {} file(s)", rules.size(), files.size());
    }
}
