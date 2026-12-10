package com.cybersicilian.exile_core.world.update;

import com.cybersicilian.exile.rules.world.WorldUpdateLedger;
import com.cybersicilian.exile.rules.world.WorldUpdateLedger.Replay;
import com.cybersicilian.exile.rules.world.WorldUpdateLedger.Update;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Reads the world update files, {@code data/<namespace>/exile/world_updates/*.json}, one per release that changes
 * world generation (docs/worldgen.md, "World updates"):
 * <pre>{@code
 * { "epoch": 1, "note": "Tin ore (#1234)", "dimensions": ["minecraft:overworld"],
 *   "replay": ["exile_ores:tin", { "feature": "exile_core:geothermal_vent", "max_inhabited_ticks": 6000 }],
 *   "rename_blocks": { "oldmod:tin_ore": "exile_ores:tin_ore" } }
 * }</pre>
 * {@code dimensions} defaults to the Overworld, {@code replay} and {@code rename_blocks} to none (the update then only
 * regenerates unused land). {@code rename_blocks} carries a cut mod's blocks in kept land over to their replacements.
 * A data pack overrides a file at the same path, as with any data. A file that doesn't parse is logged and skipped,
 * so a typo never stops a server.
 */
public final class WorldUpdateFiles {
    public static final String DIR = "exile/world_updates";
    private static final String OVERWORLD = "minecraft:overworld";

    private WorldUpdateFiles() {}

    public static WorldUpdateLedger load(ResourceManager resources) {
        Map<ResourceLocation, Resource> found = resources.listResources(DIR, id -> id.getPath().endsWith(".json"));
        List<Update> updates = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Resource> e : found.entrySet()) {
            try (Reader reader = e.getValue().openAsReader()) {
                updates.add(update(JsonParser.parseReader(reader).getAsJsonObject()));
            } catch (Exception ex) {
                ExileCore.LOGGER.error("World updates: skipping {}: {}", e.getKey(), ex.toString());
            }
        }
        WorldUpdateLedger ledger = WorldUpdateLedger.of(updates);
        if (ledger.latest() > 0) {
            ExileCore.LOGGER.info("World updates: {} updates, newest epoch {}", updates.size(), ledger.latest());
        }
        return ledger;
    }

    static Update update(JsonObject o) {
        Set<String> dimensions = new LinkedHashSet<>();
        if (o.has("dimensions")) o.getAsJsonArray("dimensions").forEach(d -> dimensions.add(id(d.getAsString())));
        else dimensions.add(OVERWORLD);
        List<Replay> replay = new ArrayList<>();
        if (o.has("replay")) o.getAsJsonArray("replay").forEach(r -> replay.add(replay(r)));
        Map<String, String> renames = new LinkedHashMap<>();
        if (o.has("rename_blocks")) {
            o.getAsJsonObject("rename_blocks").entrySet()
                    .forEach(r -> renames.put(id(r.getKey()), id(r.getValue().getAsString())));
        }
        String note = o.has("note") ? o.get("note").getAsString() : "";
        return new Update(o.get("epoch").getAsInt(), note, dimensions, replay, renames);
    }

    private static Replay replay(JsonElement e) {
        if (e.isJsonPrimitive()) return new Replay(id(e.getAsString()), Replay.ANYWHERE);
        JsonObject o = e.getAsJsonObject();
        long max = o.has("max_inhabited_ticks") ? o.get("max_inhabited_ticks").getAsLong() : Replay.ANYWHERE;
        return new Replay(id(o.get("feature").getAsString()), max);
    }

    /** An id spelled as the registry spells it (a bare path is {@code minecraft:}'s). */
    private static String id(String raw) { return ResourceLocation.parse(raw).toString(); }
}
