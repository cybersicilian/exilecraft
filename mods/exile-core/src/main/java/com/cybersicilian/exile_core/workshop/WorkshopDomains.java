package com.cybersicilian.exile_core.workshop;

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
 *   "speed_per_kind": 0.08, "min_time_factor": 0.5, "yield_stat": "chemistry.recovery" }</pre>
 * {@code skill} sets the grid ring (its level's ring cap); {@code skills} are trained by every recipe that names none
 * of its own (default: {@code skill}). {@code heat} adds the {@code heat} kind for a burning appliance.
 * {@code yield_stat} is a flat skill bonus read as the chance of one more result. The appliances are the block tags
 * {@code exile_core:workshop/<domain>/appliances} and {@code exile_core:workshop/<domain>/<kind>}. A domain with no
 * file uses the defaults, with the domain id as its skill.
 */
public final class WorkshopDomains extends SimpleJsonResourceReloadListener {
    public static final WorkshopDomains INSTANCE = new WorkshopDomains();

    public record Domain(String id, String skill, List<String> skills, boolean heat, int maxBlocks, double speedPerKind,
                         double minTimeFactor, @Nullable String yieldStat) {
        /** The appliance tags' prefix. */
        public String prefix() { return "workshop/" + id + "/"; }

        static Domain defaults(String id) { return new Domain(id, id, List.of(id), true, 48, 0.08, 0.5, null); }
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
                o.has("yield_stat") ? GsonHelper.getAsString(o, "yield_stat") : null);
    }

    public Domain get(String id) { return domains.getOrDefault(id, Domain.defaults(id)); }
}
