package com.cybersicilian.exile_legends.raids.siege;

import com.cybersicilian.exile_legends.raids.invasion.InvasionDefinition;
import com.google.gson.Gson;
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
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

/**
 * Attacker-culture siege musters ({@code data/<ns>/legends/sieges/<culture>.json}, #1910): parsed as
 * {@link InvasionDefinition}s with {@code "when": "siege"} and {@code "target": "block"} on the town's standard.
 */
public final class SiegeDefinitions extends SimpleJsonResourceReloadListener {
    public static final SiegeDefinitions INSTANCE = new SiegeDefinitions();
    private static final Logger LOG = LogUtils.getLogger();

    private volatile Map<String, InvasionDefinition> byId = Map.of();
    private volatile Map<String, InvasionDefinition> byCulture = Map.of();

    private SiegeDefinitions() {
        super(new Gson(), "legends/sieges");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, InvasionDefinition> nextIds = new LinkedHashMap<>();
        Map<String, InvasionDefinition> nextCultures = new LinkedHashMap<>();
        files.forEach((rl, json) -> {
            try {
                String id = rl.getNamespace() + ":siege/" + rl.getPath();
                InvasionDefinition d = InvasionDefinition.parse(id, json.getAsJsonObject());
                if (d.requires().stream().allMatch(ModList.get()::isLoaded)) {
                    nextIds.put(d.id(), d);
                    nextCultures.put(rl.getPath(), d);
                }
            } catch (RuntimeException e) {
                LOG.error("Siege {} skipped: {}", rl, e.getMessage());
            }
        });
        byId = Map.copyOf(nextIds);
        byCulture = Map.copyOf(nextCultures);
        LOG.info("Loaded {} realm sieges", byId.size());
    }

    public Collection<InvasionDefinition> all() {
        return byId.values();
    }

    public Optional<InvasionDefinition> get(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    /** The siege muster for attacker culture {@code culture}, falling back to any loaded siege definition. */
    public Optional<InvasionDefinition> forCulture(String culture) {
        if (culture != null && byCulture.containsKey(culture)) return Optional.of(byCulture.get(culture));
        return byId.values().stream().findFirst();
    }
}
