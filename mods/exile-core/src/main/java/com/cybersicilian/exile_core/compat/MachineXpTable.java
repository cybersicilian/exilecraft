package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.fml.ModList;

/**
 * Engineering XP per machine block (Skills and perks tab: Engineering), from {@code data/<ns>/exile/machine_xp/*.json}:
 * <pre>{ "create:mechanical_press": { "build": 10, "first_run": 8 } }</pre>
 * {@code build} pays for placing the block, {@code first_run} (before the firsts multiplier) for the first run of
 * each recipe on it. Keys are block ids; a missing mod's ids are simply never matched.
 */
public final class MachineXpTable extends SimpleJsonResourceReloadListener {
    public static final MachineXpTable INSTANCE = new MachineXpTable();

    public record Machine(double build, double firstRun) {}

    private final Map<ResourceLocation, Machine> byBlock = new HashMap<>();

    private MachineXpTable() { super(new Gson(), "exile/machine_xp"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        byBlock.clear();
        var profiles = new ObjectOpenHashSet<Machine>();
        files.forEach((file, json) -> {
            try {
                for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
                    JsonObject o = e.getValue().getAsJsonObject();
                    byBlock.put(ResourceLocation.parse(e.getKey()), profiles.addOrGet(new Machine(
                            GsonHelper.getAsDouble(o, "build", 0), GsonHelper.getAsDouble(o, "first_run", 0))));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad machine XP file {}: {}", file, ex.getMessage());
            }
        });
        ExileCore.LOGGER.info("Exile Core: {} machine XP entries; machine namespaces {}", byBlock.size(), loadedNamespaces());
    }

    /** The row for this block id, or null. */
    public Machine get(ResourceLocation blockId) { return byBlock.get(blockId); }

    /** Every row, by block id (read-only). */
    public Map<ResourceLocation, Machine> rows() { return Collections.unmodifiableMap(byBlock); }

    /** The namespaces with a row whose mod is loaded: the mods whose machines pay Engineering in this game. */
    public Set<String> loadedNamespaces() {
        Set<String> out = new TreeSet<>();
        ModList mods = ModList.get();
        for (ResourceLocation id : byBlock.keySet()) if (mods.isLoaded(id.getNamespace())) out.add(id.getNamespace());
        return out;
    }

    /** Sets (or with null, removes) one row until the next reload; returns the row it replaced. For GameTests. */
    Machine override(ResourceLocation blockId, Machine row) {
        return row == null ? byBlock.remove(blockId) : byBlock.put(blockId, row);
    }
}
