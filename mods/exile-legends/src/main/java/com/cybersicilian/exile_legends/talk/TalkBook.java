package com.cybersicilian.exile_legends.talk;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/** Reads {@code data/<ns>/legends/talk.json} from every namespace; a later option with the same id replaces one. */
public final class TalkBook extends SimplePreparableReloadListener<List<TalkRules.Option>> {
    public static final TalkBook INSTANCE = new TalkBook();
    private static volatile List<TalkRules.Option> options = List.of();

    private TalkBook() {}

    public static List<TalkRules.Option> options() {
        return options;
    }

    @Override
    protected List<TalkRules.Option> prepare(ResourceManager rm, ProfilerFiller profiler) {
        Map<String, TalkRules.Option> byId = new LinkedHashMap<>();
        for (String ns : rm.getNamespaces()) {
            Optional<Resource> res = rm.getResource(ResourceLocation.fromNamespaceAndPath(ns, "legends/talk.json"));
            if (res.isEmpty()) continue;
            try (Reader reader = res.get().openAsReader()) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                for (JsonElement e : root.getAsJsonArray("options")) {
                    JsonObject o = e.getAsJsonObject();
                    List<String> when = new ArrayList<>();
                    if (o.has("when")) o.getAsJsonArray("when").forEach(w -> when.add(w.getAsString()));
                    String id = o.get("id").getAsString();
                    byId.put(id, new TalkRules.Option(id, o.has("order") ? o.get("order").getAsInt() : 0, when));
                }
            } catch (Exception ex) {
                com.mojang.logging.LogUtils.getLogger().warn("Bad legends/talk.json in {}: {}", ns, ex.toString());
            }
        }
        return List.copyOf(byId.values());
    }

    @Override
    protected void apply(List<TalkRules.Option> loaded, ResourceManager rm, ProfilerFiller profiler) {
        options = loaded;
    }
}
