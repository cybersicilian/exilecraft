package com.cybersicilian.exile_core.critters.vat;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * Per-creature keys a genome sample leaves out (#2611), on top of {@link Genomes}' common list: the saved data that
 * makes a modded (or vanilla) creature one individual, such as a bee's hive, a turtle's home beach or a tamed pet's
 * collar. Read from {@code data/<ns>/exile/genome_strip/*.json}:
 * <pre>{ "minecraft:bee": ["HivePos", "FlowerPos"], "alexsmobs:*": ["HomePos"] }</pre>
 * A creature id takes its own keys and its namespace's {@code ns:*} keys; a key ending in {@code *} strips every key
 * with that prefix. Any datapack can add a file; files merge.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class GenomeStrips extends SimpleJsonResourceReloadListener {
    private static final GenomeStrips INSTANCE = new GenomeStrips();
    private volatile Map<String, List<String>> keys = Map.of();

    private GenomeStrips() {
        super(new Gson(), "exile/genome_strip");
    }

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent e) {
        e.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, List<String>> out = new HashMap<>();
        new TreeMap<>(files).forEach((file, json) -> {
            try {
                GsonHelper.convertToJsonObject(json, file.toString()).entrySet().forEach(e -> {
                    if (e.getKey().startsWith("_")) return;   // _comment
                    List<String> list = out.computeIfAbsent(e.getKey(), k -> new ArrayList<>());
                    e.getValue().getAsJsonArray().forEach(v -> list.add(v.getAsString()));
                });
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad genome-strip file {}: {}", file, ex.getMessage());
            }
        });
        var profiles = new ObjectOpenHashSet<List<String>>();
        out.replaceAll((k, v) -> profiles.addOrGet(List.copyOf(v)));
        keys = Map.copyOf(out);
    }

    /** Removes from {@code saved} the keys listed for its creature ({@code id}) and its namespace. */
    static void strip(CompoundTag saved) {
        String id = saved.getString("id");
        if (id.isEmpty()) return;
        Map<String, List<String>> table = INSTANCE.keys;
        int colon = id.indexOf(':');
        strip(saved, table.getOrDefault(id, List.of()));
        if (colon > 0) strip(saved, table.getOrDefault(id.substring(0, colon) + ":*", List.of()));
    }

    private static void strip(CompoundTag saved, List<String> keys) {
        for (String key : keys) {
            if (key.endsWith("*")) {
                String prefix = key.substring(0, key.length() - 1);
                saved.getAllKeys().removeIf(k -> k.startsWith(prefix));
            } else {
                saved.remove(key);
            }
        }
    }
}
