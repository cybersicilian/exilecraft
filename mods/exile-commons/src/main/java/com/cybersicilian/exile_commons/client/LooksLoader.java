package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.look.Looks;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/** Reads and merges every {@code assets/<ns>/exile_looks/*.json} (client resources; F3+T reloads). */
public final class LooksLoader extends SimplePreparableReloadListener<Looks> {
    public static final LooksLoader INSTANCE = new LooksLoader();
    private static volatile Looks current = Looks.EMPTY;
    private static final Map<String, ResourceLocation> IDS = new ConcurrentHashMap<>();

    private LooksLoader() {
    }

    public static Looks current() {
        return current;
    }

    /** A texture id string as a ResourceLocation, parsed once. */
    public static ResourceLocation id(String texture) {
        return IDS.computeIfAbsent(texture, ResourceLocation::parse);
    }

    @Override
    protected Looks prepare(ResourceManager manager, ProfilerFiller profiler) {
        Looks merged = Looks.EMPTY;
        for (var entry : manager.listResources("exile_looks", rl -> rl.getPath().endsWith(".json")).entrySet()) {
            try (Reader reader = entry.getValue().openAsReader()) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                merged = merged.merge(Looks.parse(json));
            } catch (Exception e) {
                ExileCommons.LOG.error("Looks table {} is invalid: {}", entry.getKey(), e.toString());
            }
        }
        return merged;
    }

    @Override
    protected void apply(Looks looks, ResourceManager manager, ProfilerFiller profiler) {
        current = looks;
        LookBaker.clear(); // baked looks may hold old layers
        ExileCommons.LOG.info("Loaded looks: {} bodies, {} hair styles, {} outfit roles", looks.bodies().size(),
                looks.hair().size(), looks.outfits().size());
    }
}
