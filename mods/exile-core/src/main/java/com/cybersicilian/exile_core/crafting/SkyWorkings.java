package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.recipes.IdPatterns;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.Level;

/**
 * Workings that come off a station only under the night sky, or only under a phase of the moon (the observatory,
 * docs/crafting-stations.md § Arcana, #2904), from {@code data/<ns>/exile/sky_workings/*.json}:
 * <pre>{ "recipes": ["ars_nouveau:archmage_book_upgrade"], "night": true, "moon_phases": [0, 1, 7], "above_clouds": false }</pre>
 * Night is the sun over the station ({@link LocalSky#nightAt}: the place's own sun under the globe's sky). A phase is
 * vanilla's moon phase (0 full, 4 new); a phase rule is a night rule too, since the moon is read off the night sky.
 * By day, or under the wrong moon, the work is refused with the {@code TIME} mark. Recipes are ids or globs
 * ({@link IdPatterns}); the first rule naming a recipe wins. Any station reads it; the Arcana bench is the one whose
 * recipes are named.
 */
public final class SkyWorkings extends SimpleJsonResourceReloadListener {
    public static final SkyWorkings INSTANCE = new SkyWorkings();

    /** The Welkin, above the clouds (Exile Wilderness; named here so Core needs no compile dependency). */
    static final ResourceKey<Level> WELKIN =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("exile_wilderness", "welkin"));

    /**
     * One rule: night only, and if {@code phases} is not empty, only under one of those moon phases; with
     * {@code aboveClouds}, only in the Welkin, where the whole sky stands open over the cloud sea (#3393).
     */
    public record Rule(boolean night, Set<Integer> phases, IdPatterns recipes, boolean aboveClouds) {
        public Rule(boolean night, Set<Integer> phases) { this(night, phases, IdPatterns.NONE, false); }

        /** Whether the sky over {@code pos} lets the working come off now. */
        public boolean holds(ServerLevel level, BlockPos pos) {
            if (aboveClouds && level.dimension() != WELKIN) return false;
            if ((night || !phases.isEmpty()) && !LocalSky.nightAt(level, pos)) return false;
            return phases.isEmpty() || phases.contains(level.getMoonPhase());
        }
    }

    private volatile IdPatterns.Index<Rule> current = new IdPatterns.Index<>(List.of(), Rule::recipes);

    private SkyWorkings() { super(new Gson(), "exile/sky_workings"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Rule> rules = new ArrayList<>();
        files.forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                List<String> ids = new ArrayList<>();
                GsonHelper.getAsJsonArray(o, "recipes").forEach(r -> ids.add(r.getAsString()));
                Set<Integer> phases = new TreeSet<>();
                if (o.has("moon_phases")) GsonHelper.getAsJsonArray(o, "moon_phases").forEach(p -> phases.add(Math.floorMod(p.getAsInt(), 8)));
                rules.add(new Rule(GsonHelper.getAsBoolean(o, "night", false), Set.copyOf(phases), new IdPatterns(ids),
                        GsonHelper.getAsBoolean(o, "above_clouds", false)));
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad sky working file {}: {}", file, ex.getMessage());
            }
        });
        current = new IdPatterns.Index<>(rules, Rule::recipes);
        ExileCore.LOGGER.info("Exile Core: {} sky working rules", rules.size());
    }

    /** The rule naming this recipe, or null. */
    @Nullable
    public Rule rule(ResourceLocation recipe) {
        return current.match(recipe.getNamespace(), recipe.getPath());
    }

    /** Whether {@code recipe} may come off at {@code pos} now: true when no rule names it. */
    public boolean allows(ServerLevel level, BlockPos pos, ResourceLocation recipe) {
        Rule r = rule(recipe);
        return r == null || r.holds(level, pos);
    }
}
