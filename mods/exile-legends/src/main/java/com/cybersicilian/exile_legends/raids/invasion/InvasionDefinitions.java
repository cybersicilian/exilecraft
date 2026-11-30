package com.cybersicilian.exile_legends.raids.invasion;

import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/** Every invasion in {@code data/<ns>/legends/invasions/*.json}; a broken file is logged and skipped. */
public final class InvasionDefinitions extends SimpleJsonResourceReloadListener {
    public static final InvasionDefinitions INSTANCE = new InvasionDefinitions();
    private static final Logger LOG = LogUtils.getLogger();
    private volatile Map<String, InvasionDefinition> byId = Map.of();

    private InvasionDefinitions() {
        super(new com.google.gson.Gson(), "legends/invasions");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, InvasionDefinition> next = new LinkedHashMap<>();
        files.forEach((rl, json) -> {
            try {
                next.put(rl.toString(), InvasionDefinition.parse(rl.toString(), json.getAsJsonObject()));
            } catch (RuntimeException e) {
                LOG.error("Invasion {} skipped: {}", rl, e.getMessage());
            }
        });
        byId = Map.copyOf(next);
        LOG.info("Loaded {} invasions", byId.size());
    }

    public Collection<InvasionDefinition> all() {
        return byId.values();
    }

    public Optional<InvasionDefinition> get(String id) {
        return Optional.ofNullable(byId.get(id));
    }
}
