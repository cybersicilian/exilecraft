package com.cybersicilian.exile_core.scene;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Every scene in the data packs: {@code data/<ns>/exile/scenes/<id>.json}, id {@code <ns>:<id>}. Each file is read
 * once to check it (a bad one is logged and left out) and kept as text, which is what the play packet carries.
 */
final class SceneTable extends SimpleJsonResourceReloadListener {
    static final SceneTable INSTANCE = new SceneTable();

    /** A loaded scene: its text for the client, and what the server needs to know about it. */
    record Entry(String json, SceneSpec spec) {}

    private volatile Map<ResourceLocation, Entry> scenes = Map.of();

    private SceneTable() { super(new Gson(), "exile/scenes"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, Entry> out = new HashMap<>();
        files.forEach((id, json) -> {
            try {
                out.put(id, new Entry(json.toString(), SceneSpec.parse(json.getAsJsonObject())));
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad scene {}: {}", id, ex.getMessage());
            }
        });
        scenes = Map.copyOf(out);
    }

    /** Adds or replaces one scene until the next reload: a GameTest's own scene, without a file in the pack. */
    void define(ResourceLocation id, JsonElement json) {
        Map<ResourceLocation, Entry> out = new HashMap<>(scenes);
        out.put(id, new Entry(json.toString(), SceneSpec.parse(json.getAsJsonObject())));
        scenes = Map.copyOf(out);
    }

    Entry get(ResourceLocation id) { return scenes.get(id); }

    Set<ResourceLocation> ids() { return scenes.keySet(); }
}
