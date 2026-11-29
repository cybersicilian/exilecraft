package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Other mods' structures that keep their buildings but join ours: each gets a generated name in one of our
 * cultures, the same discovery title, and the same record the map reads. The list is data
 * (data/exile_wilderness/landmarks/adopted.json: structure id -> culture, title patterns, label), so a structure
 * joins without code. Boss lairs, Cataclysm's ruins, Iron's towers and the vanilla structures not yet rebuilt are on it.
 */
public final class AdoptedLandmarks {
    private static final Logger LOG = LoggerFactory.getLogger("exile_wilderness");
    static final ResourceLocation CONFIG = ExileWilderness.id("landmarks/adopted.json");
    private static final Map<MinecraftServer, Map<ResourceLocation, Entry>> CACHE = new WeakHashMap<>();

    public record Entry(LandmarkNames.Culture culture, List<String> titles, String label) {
    }

    private AdoptedLandmarks() {
    }

    static synchronized Map<ResourceLocation, Entry> get(MinecraftServer server) {
        return CACHE.computeIfAbsent(server, AdoptedLandmarks::load);
    }

    private static Map<ResourceLocation, Entry> load(MinecraftServer server) {
        Map<ResourceLocation, Entry> out = new HashMap<>();
        Optional<Resource> res = server.getResourceManager().getResource(CONFIG);
        if (res.isEmpty()) {
            return out;
        }
        try (Reader r = res.get().openAsReader()) {
            JsonObject root = JsonParser.parseReader(r).getAsJsonObject().getAsJsonObject("structures");
            for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                JsonObject o = e.getValue().getAsJsonObject();
                List<String> titles = new ArrayList<>();
                o.getAsJsonArray("titles").forEach(t -> titles.add(t.getAsString()));
                out.put(ResourceLocation.parse(e.getKey()), new Entry(LandmarkNames.culture(o.get("culture").getAsString()),
                        titles, o.get("label").getAsString()));
            }
        } catch (Exception ex) {
            LOG.error("Couldn't read {}: {}", CONFIG, ex.toString());
        }
        LOG.info("Adopted landmarks: {} structures from other mods take our names and titles", out.size());
        return out;
    }
}
