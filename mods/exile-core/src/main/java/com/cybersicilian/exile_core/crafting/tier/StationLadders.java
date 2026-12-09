package com.cybersicilian.exile_core.crafting.tier;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.station.StationLadder;
import com.cybersicilian.exile.rules.station.StationTier;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Every crafting station family's ladder (docs/crafting-stations.md), from
 * {@code data/<ns>/exile/station_ladders/<family>.json}:
 * <pre>{ "domain": "joinery", "tiers": [
 *   { "station": "exile_core:workbench", "act": 1, "skill": "construction", "level": 0, "places": 4, "ring": 3,
 *     "grade": "plain", "units_per_stroke": 4, "parts": [], "workroom": false }, ... ] }</pre>
 * Tiers are listed in order. A grid family (general crafting) gives each tier its {@code ring}, the grid side it
 * works to; a tray family (the artisan processes) gives {@code places} and {@code units_per_stroke}. {@code parts} are kinds of the workshop {@code domain} that must touch the station
 * ({@code exile_core:workshop/<domain>/<kind>} block tags); {@code workroom} asks for the family's dedicated room.
 * {@code "formed": "<multiblock id>"} makes a formed machine a tier (#2396): the tier stands when that machine is
 * formed beside the station (a part of kind {@code formed:<id>}), and its station defaults to the tier below's. A
 * family is a station's when one of its tiers names the station's block. Another mod's family is one data file.
 */
public final class StationLadders extends SimpleJsonResourceReloadListener {
    public static final StationLadders INSTANCE = new StationLadders();

    private final Map<String, StationLadder> families = new TreeMap<>();

    private StationLadders() { super(new Gson(), "exile/station_ladders"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        families.clear();
        files.forEach((file, json) -> {
            try {
                StationLadder ladder = parse(file.getPath(), json.getAsJsonObject());
                families.put(ladder.family(), ladder);
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad station ladder {}: {}", file, ex.getMessage());
            }
        });
        ExileCore.LOGGER.info("Exile Core: {} station ladders", families.size());
    }

    /** One ladder file read; public for GameTests that build their own. */
    public static StationLadder parse(String family, JsonObject o) {
        String domain = GsonHelper.getAsString(o, "domain", family);
        List<StationTier> tiers = new ArrayList<>();
        int rank = 1;
        String station = null;
        for (JsonElement e : GsonHelper.getAsJsonArray(o, "tiers")) {
            JsonObject t = e.getAsJsonObject();
            Set<String> parts = new HashSet<>();
            if (t.has("parts")) for (JsonElement p : GsonHelper.getAsJsonArray(t, "parts")) parts.add(p.getAsString());
            // a formed machine as a tier (#2396): it must stand formed, touching the station, which is the tier
            // below's unless the entry names one; unformed, the station falls back to that tier below
            if (t.has("formed")) parts.add(StationTiers.FORMED + GsonHelper.getAsString(t, "formed"));
            station = t.has("formed") && !t.has("station") && station != null ? station : GsonHelper.getAsString(t, "station");
            int ring = GsonHelper.getAsInt(t, "ring", 3);
            tiers.add(new StationTier(rank++, station, GsonHelper.getAsInt(t, "act", 0),
                    // named, not require: a data skill (the lab's Chemistry) may load after the ladders
                    Skill.named(GsonHelper.getAsString(t, "skill")), GsonHelper.getAsInt(t, "level", 0),
                    GsonHelper.getAsInt(t, "places", ring * ring), ring,
                    ForgeQuality.valueOf(GsonHelper.getAsString(t, "grade", "plain").toUpperCase(Locale.ROOT)),
                    GsonHelper.getAsInt(t, "units_per_stroke", 4), parts, GsonHelper.getAsBoolean(t, "workroom", false)));
        }
        return new StationLadder(family, domain, tiers);
    }

    /** The family whose tiers stand on this station block, if any. */
    public Optional<StationLadder> forStation(ResourceLocation station) {
        String id = station.toString();
        for (StationLadder l : families.values()) if (l.has(id)) return Optional.of(l);
        return Optional.empty();
    }

    public Optional<StationLadder> family(String family) { return Optional.ofNullable(families.get(family)); }

    /** Loads a ladder directly (GameTests that build their own). */
    public void put(StationLadder ladder) { families.put(ladder.family(), ladder); }

    /** Drops a ladder a GameTest loaded. */
    public void drop(String family) { families.remove(family); }
}
