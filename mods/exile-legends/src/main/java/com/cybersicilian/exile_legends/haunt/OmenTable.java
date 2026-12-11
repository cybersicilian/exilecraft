package com.cybersicilian.exile_legends.haunt;

import com.cybersicilian.exile_legends.ExileLegends;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Data-driven Haunt omens loaded from {@code data/<namespace>/exile/omens/*.json} (#3240).
 * Each omen is a verb that changes what a Haunt run does when socketed into a Haunt Lantern's frame.
 */
public final class OmenTable extends SimpleJsonResourceReloadListener {
    public static final OmenTable INSTANCE = new OmenTable();

    public record OmenDef(ResourceLocation id, String name, String effect, int weight, int minDepth) {
    }

    private static volatile Map<ResourceLocation, OmenDef> byId = Map.of();

    private OmenTable() {
        super(new Gson(), "exile/omens");
    }

    public static Collection<OmenDef> all() {
        return byId.values();
    }

    public static Optional<OmenDef> get(ResourceLocation id) {
        return id == null ? Optional.empty() : Optional.ofNullable(byId.get(id));
    }

    public static Optional<OmenDef> getByString(String raw) {
        if (raw == null || raw.isBlank()) return Optional.empty();
        ResourceLocation id = raw.contains(":")
                ? ResourceLocation.tryParse(raw)
                : ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, raw);
        return get(id);
    }

    /** Rolls one eligible omen weighted by {@link OmenDef#weight()} for {@code depth}. */
    public static Optional<OmenDef> roll(RandomSource random, int depth) {
        List<OmenDef> eligible = new ArrayList<>();
        int total = 0;
        for (OmenDef def : byId.values()) {
            if (def.weight() > 0 && def.minDepth() <= Math.max(0, depth)) {
                eligible.add(def);
                total += def.weight();
            }
        }
        if (eligible.isEmpty() || total <= 0) return Optional.empty();
        int pick = random.nextInt(total);
        int cursor = 0;
        for (OmenDef def : eligible) {
            cursor += def.weight();
            if (pick < cursor) return Optional.of(def);
        }
        return Optional.of(eligible.get(eligible.size() - 1));
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, OmenDef> loaded = new LinkedHashMap<>();
        files.forEach((id, el) -> {
            try {
                JsonObject o = el.getAsJsonObject();
                String name = o.has("name") ? o.get("name").getAsString() : id.getPath();
                String effect = o.has("effect") ? o.get("effect").getAsString() : id.getPath();
                int weight = o.has("weight") ? Math.max(0, o.get("weight").getAsInt()) : 10;
                int minDepth = o.has("min_depth") ? Math.max(0, o.get("min_depth").getAsInt()) : 0;
                loaded.put(id, new OmenDef(id, name, effect, weight, minDepth));
            } catch (RuntimeException ex) {
                ExileLegends.LOG.error("Bad omen {}: {}", id, ex.getMessage());
            }
        });
        byId = Collections.unmodifiableMap(loaded);
    }
}
