package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile.rules.gear.HollowingRules;
import com.cybersicilian.exile.rules.gear.HollowingRules.Table;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * Loads the data-driven Hollowing outcome table from {@code data/<ns>/exile_tinkers/hollowing/*.json} (#3244).
 * Falls back to {@link Table#DEFAULT} when no pack overrides it.
 */
public final class HollowingTable extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new Gson();
    private static final String FOLDER = "exile_tinkers/hollowing";
    private static volatile Table current = Table.DEFAULT;

    private HollowingTable() {
        super(GSON, FOLDER);
    }

    public static void addReloadListener(AddReloadListenerEvent event) {
        event.addListener(new HollowingTable());
    }

    public static Table current() {
        return current;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Table loaded = Table.DEFAULT;
        for (Map.Entry<ResourceLocation, JsonElement> entry : files.entrySet()) {
            try {
                loaded = HollowingRules.parse(entry.getValue().toString());
            } catch (RuntimeException ex) {
                ExileTinkers.LOGGER.error("Bad hollowing table {}: {}", entry.getKey(), ex.getMessage());
            }
        }
        current = loaded;
    }
}
