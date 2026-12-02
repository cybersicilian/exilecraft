package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.look.Looks;
import com.cybersicilian.exile_core.look.client.LookBaker;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/** Reads and merges every {@code assets/<ns>/exile_looks/*.json} (client resources; F3+T reloads). */
public final class LooksLoader extends SimplePreparableReloadListener<Looks> {
    public static final LooksLoader INSTANCE = new LooksLoader();
    private static volatile Looks current = Looks.EMPTY;

    private LooksLoader() {
    }

    public static Looks current() {
        return current;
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
        FolkLayer.clear();
        ExileCommons.LOG.info("Loaded looks: {} roles, {} village accents, {} named people", looks.roles().size(),
                looks.accents().size(), looks.people().size());
    }
}
