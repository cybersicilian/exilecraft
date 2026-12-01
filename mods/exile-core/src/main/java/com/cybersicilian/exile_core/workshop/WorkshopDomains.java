package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Each workshop's settings, from {@code data/<ns>/exile/workshops/<domain>.json} (docs/workshops.md):
 * <pre>{ "skill": "chemistry", "skills": ["chemistry"], "heat": true, "max_blocks": 48,
 *   "speed_per_kind": 0.08, "min_time_factor": 0.5, "yield_stat": "chemistry.recovery", "stroke": 0.05,
 *   "boosts": [ { "condition": "@water", "on": "tub", "time": 0.5 }, { "condition": "vent", "smoke": 0.5 } ] }</pre>
 * {@code skill} sets the grid ring (its level's ring cap); {@code skills} are trained by every recipe that names none
 * of its own (default: {@code skill}). {@code heat} adds the {@code heat} kind for a burning appliance.
 * {@code yield_stat} is a flat skill bonus read as the chance of one more result. {@code stroke} is the share of a
 * batch's time one stroke of hand work takes off (twice that with an item in {@code exile_core:workshop/<domain>/tools},
 * #1158). {@code boosts} are what the world does for a recipe ({@link Workshop.Boost}, #1159): a condition is a
 * {@code @} kind the scanner reads off an appliance's place ({@code @water}, {@code @heat/hot}) or any appliance kind
 * ({@code vent}); boosts only ever help, so no recipe needs one. The appliances are the block tags
 * {@code exile_core:workshop/<domain>/appliances} and {@code exile_core:workshop/<domain>/<kind>}. {@code grid_hub}
 * names the kind that makes a room of a grid-station workshop ({@code crafting/StationRooms}: the carpenter's shop,
 * the Arcana study): a grid station in {@code workshop/<domain>/grid} standing in such a room reads every shelf of it.
 * A domain with no file uses the defaults, with the domain id as its skill.
 */
public final class WorkshopDomains extends SimpleJsonResourceReloadListener {
    public static final WorkshopDomains INSTANCE = new WorkshopDomains();

    public record Domain(String id, String skill, List<String> skills, boolean heat, int maxBlocks, double speedPerKind,
                         double minTimeFactor, @Nullable String yieldStat, double stroke, List<Workshop.Boost> boosts,
                         @Nullable String gridHub) {
        /** The appliance tags' prefix. */
        public String prefix() { return "workshop/" + id + "/"; }

        static Domain defaults(String id) {
            return new Domain(id, id, List.of(id), true, 48, 0.08, 0.5, null, 0.05, List.of(), null);
        }
    }

    private final Map<String, Domain> domains = new TreeMap<>();

    private WorkshopDomains() { super(new Gson(), "exile/workshops"); }

    /** Loads the files directly (a remote client's copy). */
    public void load(Map<ResourceLocation, JsonElement> files) { apply(files, null, null); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        domains.clear();
        files.forEach((file, json) -> {
            String id = file.getPath();
            try {
                domains.put(id, parse(id, json.getAsJsonObject()));
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad workshop {}: {}", file, ex.getMessage());
            }
        });
        ExileCore.LOGGER.info("Exile Core: {} workshops", domains.size());
    }

    static Domain parse(String id, JsonObject o) {
        Domain d = Domain.defaults(id);
        String skill = GsonHelper.getAsString(o, "skill", d.skill());
        List<String> skills = new ArrayList<>();
        if (o.has("skills")) for (JsonElement s : GsonHelper.getAsJsonArray(o, "skills")) skills.add(s.getAsString());
        if (skills.isEmpty()) skills.add(skill);
        return new Domain(id, skill, List.copyOf(skills), GsonHelper.getAsBoolean(o, "heat", d.heat()),
                GsonHelper.getAsInt(o, "max_blocks", d.maxBlocks()),
                GsonHelper.getAsDouble(o, "speed_per_kind", d.speedPerKind()),
                GsonHelper.getAsDouble(o, "min_time_factor", d.minTimeFactor()),
                o.has("yield_stat") ? GsonHelper.getAsString(o, "yield_stat") : null,
                GsonHelper.getAsDouble(o, "stroke", d.stroke()), boosts(o),
                o.has("grid_hub") ? GsonHelper.getAsString(o, "grid_hub") : null);
    }

    private static List<Workshop.Boost> boosts(JsonObject o) {
        List<Workshop.Boost> out = new ArrayList<>();
        if (o.has("boosts")) for (JsonElement e : GsonHelper.getAsJsonArray(o, "boosts")) {
            JsonObject b = e.getAsJsonObject();
            out.add(new Workshop.Boost(GsonHelper.getAsString(b, "condition"), b.has("on") ? GsonHelper.getAsString(b, "on") : null,
                    GsonHelper.getAsDouble(b, "time", 1), GsonHelper.getAsDouble(b, "smoke", 1)));
        }
        return List.copyOf(out);
    }

    public Domain get(String id) { return domains.getOrDefault(id, Domain.defaults(id)); }

    /** Every workshop with a file. */
    public java.util.Collection<Domain> all() { return List.copyOf(domains.values()); }
}
