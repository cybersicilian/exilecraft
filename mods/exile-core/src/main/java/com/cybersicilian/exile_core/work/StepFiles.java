package com.cybersicilian.exile_core.work;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * Every station process as plain data (docs/crafting-stations.md § The step file, #2155), from
 * {@code data/<ns>/exile/station_steps/<family>/<process>.json}. The files are kept as read: the economy pushes them
 * as they are to its database, where the rules crate's {@code econ::steps} reads the same schema, so their meaning
 * lives in the data and not in either side's code.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class StepFiles extends SimpleJsonResourceReloadListener {
    public static final StepFiles INSTANCE = new StepFiles();

    private final Map<ResourceLocation, JsonObject> files = new TreeMap<>();
    private final Map<ResourceLocation, StepProcess> parsed = new TreeMap<>();

    private StepFiles() {
        super(new Gson(), "exile/station_steps");
    }

    @SubscribeEvent
    public static void register(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> found, ResourceManager rm, ProfilerFiller profiler) {
        files.clear();
        parsed.clear();
        found.forEach((id, json) -> {
            try {
                put(id, json.getAsJsonObject());
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad station-step file {}: {}", id, ex.getMessage());
            }
        });
        ExileCore.LOGGER.info("Exile Core: {} station-step files", files.size());
    }

    /** Every file, by id. */
    public Map<ResourceLocation, JsonObject> all() {
        return Collections.unmodifiableMap(files);
    }

    /** Every process, parsed, by id. */
    public Map<ResourceLocation, StepProcess> processes() {
        return Collections.unmodifiableMap(parsed);
    }

    /** Loads a file directly (GameTests and checks that bring their own); throws on a file that doesn't parse. */
    public void put(ResourceLocation id, JsonObject file) {
        StepProcess p = StepProcess.parse(file);
        files.put(id, file);
        parsed.put(id, p);
    }

    /** Every item id and {@code #tag} a file's product, steps and tier steps name, for mapping them to goods. */
    public static Set<String> stacks(JsonObject file) {
        Set<String> out = new TreeSet<>();
        List<JsonObject> steps = new ArrayList<>();
        if (file.has("product")) stack(file.getAsJsonObject("product"), out);
        array(file, "steps").forEach(s -> steps.add(s.getAsJsonObject()));
        if (file.has("tiers")) {
            file.getAsJsonObject("tiers").entrySet()
                    .forEach(t -> array(t.getValue().getAsJsonObject(), "add").forEach(s -> steps.add(s.getAsJsonObject())));
        }
        for (JsonObject s : steps) {
            for (String side : List.of("inputs", "outputs")) array(s, side).forEach(e -> stack(e.getAsJsonObject(), out));
        }
        return out;
    }

    private static JsonArray array(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonArray() ? o.getAsJsonArray(key) : new JsonArray();
    }

    private static void stack(JsonObject s, Set<String> out) {
        if (s.has("item")) out.add(s.get("item").getAsString());
        if (s.has("tag")) out.add("#" + s.get("tag").getAsString().replaceFirst("^#", ""));
    }
}
