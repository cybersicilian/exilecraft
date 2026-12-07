package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.Irrigation;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The finite world's farm limits (design bible: Finite world), from {@code data/<ns>/exile/finite_world/*.json}:
 * <pre>{ "mob_loot": { "enabled": true, "player_radius": 16 },
 *   "breeding": { "enabled": true, "radius": 8, "max_same_kind": 12, "overrides": { "minecraft:chicken": 16 } },
 *   "irrigation": { "parched_growth": 0.333, "stage_mb": 25, "hot_factor": 1.5, "source_mb": 1000 },
 *   "spawners": { "enabled": true, "max_spawns": 64 },
 *   "trial_spawners": { "enabled": true, "max_trials": 3 } }</pre>
 * {@code player_radius}: a mob that dies with no real player this close (and not killed by one) drops only basic loot.
 * {@code max_same_kind}: animals of the parents' kind within {@code radius} blocks at which breeding is refused;
 * {@code overrides} sets it per entity type. {@code irrigation} tunes {@link Irrigation} (#475, {@link FieldWater}).
 * {@code spawners}: mobs a monster spawner makes before it runs dry ({@link DrySpawners}, #778).
 * {@code trial_spawners}: trials (waves cleared) a trial spawner runs before it stays in cooldown for good
 * ({@link DryTrialSpawners}, #2504). Later files override
 * earlier keys; with no file the defaults hold.
 */
public final class FiniteWorldTable extends SimpleJsonResourceReloadListener {
    public static final FiniteWorldTable INSTANCE = new FiniteWorldTable();

    /** One loaded table. */
    public record Rules(boolean mobLoot, double playerRadius, boolean breeding, double breedRadius, int maxSameKind,
                        Map<ResourceLocation, Integer> overrides) {
        public static final Rules DEFAULTS = new Rules(true, 16, true, 8, 12, Map.of());

        public int capFor(ResourceLocation type) { return overrides.getOrDefault(type, maxSameKind); }
    }

    private volatile Rules rules = Rules.DEFAULTS;
    private volatile Irrigation.Tuning irrigation = Irrigation.Tuning.DEFAULTS;
    private volatile SpawnerLimit spawners = SpawnerLimit.DEFAULTS;
    private volatile TrialLimit trialSpawners = TrialLimit.DEFAULTS;

    /** Monster spawners stop after {@code maxSpawns} mobs ({@link DrySpawners}, #778). */
    public record SpawnerLimit(boolean enabled, int maxSpawns) {
        public static final SpawnerLimit DEFAULTS = new SpawnerLimit(true, 64);
    }

    /** Trial spawners run {@code maxTrials} trials, then stay spent in cooldown ({@link DryTrialSpawners}, #2504). */
    public record TrialLimit(boolean enabled, int maxTrials) {
        public static final TrialLimit DEFAULTS = new TrialLimit(true, 3);
    }

    private FiniteWorldTable() { super(new Gson(), "exile/finite_world"); }

    public Rules rules() { return rules; }

    /** The dry-field watering numbers (#475). */
    public Irrigation.Tuning irrigation() { return irrigation; }

    /** How many mobs a spawner makes before it runs dry (#778). */
    public SpawnerLimit spawners() { return spawners; }

    /** How many trials a trial spawner runs before it is spent (#2504). */
    public TrialLimit trialSpawners() { return trialSpawners; }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Rules r = Rules.DEFAULTS;
        Irrigation.Tuning irr = Irrigation.Tuning.DEFAULTS;
        SpawnerLimit sp = SpawnerLimit.DEFAULTS;
        TrialLimit tr = TrialLimit.DEFAULTS;
        Map<ResourceLocation, Integer> overrides = new HashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> file : files.entrySet()) {
            try {
                JsonObject root = file.getValue().getAsJsonObject();
                boolean mobLoot = r.mobLoot(), breeding = r.breeding();
                double playerRadius = r.playerRadius(), breedRadius = r.breedRadius();
                int cap = r.maxSameKind();
                if (root.has("mob_loot")) {
                    JsonObject m = GsonHelper.getAsJsonObject(root, "mob_loot");
                    mobLoot = GsonHelper.getAsBoolean(m, "enabled", mobLoot);
                    playerRadius = GsonHelper.getAsDouble(m, "player_radius", playerRadius);
                }
                if (root.has("breeding")) {
                    JsonObject b = GsonHelper.getAsJsonObject(root, "breeding");
                    breeding = GsonHelper.getAsBoolean(b, "enabled", breeding);
                    breedRadius = GsonHelper.getAsDouble(b, "radius", breedRadius);
                    cap = GsonHelper.getAsInt(b, "max_same_kind", cap);
                    if (b.has("overrides")) GsonHelper.getAsJsonObject(b, "overrides").entrySet()
                            .forEach(e -> overrides.put(ResourceLocation.parse(e.getKey()), e.getValue().getAsInt()));
                }
                if (root.has("irrigation")) irr = irrigation(GsonHelper.getAsJsonObject(root, "irrigation"), irr);
                if (root.has("spawners")) {
                    JsonObject o = GsonHelper.getAsJsonObject(root, "spawners");
                    sp = new SpawnerLimit(GsonHelper.getAsBoolean(o, "enabled", sp.enabled()),
                            Math.max(1, GsonHelper.getAsInt(o, "max_spawns", sp.maxSpawns())));
                }
                if (root.has("trial_spawners")) {
                    JsonObject o = GsonHelper.getAsJsonObject(root, "trial_spawners");
                    tr = new TrialLimit(GsonHelper.getAsBoolean(o, "enabled", tr.enabled()),
                            Math.max(1, GsonHelper.getAsInt(o, "max_trials", tr.maxTrials())));
                }
                r = new Rules(mobLoot, Math.max(0, playerRadius), breeding, Math.max(1, breedRadius), Math.max(1, cap), Map.of());
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad finite-world file {}: {}", file.getKey(), ex.getMessage());
            }
        }
        irrigation = irr;
        spawners = sp;
        trialSpawners = tr;
        rules = new Rules(r.mobLoot(), r.playerRadius(), r.breeding(), r.breedRadius(), r.maxSameKind(), Map.copyOf(overrides));
        ExileCore.LOGGER.info("Exile Core: finite world, mob loot rule {} (radius {}), breeding cap {} within {} ({} overrides)",
                rules.mobLoot(), rules.playerRadius(), rules.maxSameKind(), rules.breedRadius(), overrides.size());
    }

    private static Irrigation.Tuning irrigation(JsonObject o, Irrigation.Tuning base) {
        return new Irrigation.Tuning(GsonHelper.getAsDouble(o, "parched_growth", base.parchedGrowth()),
                GsonHelper.getAsInt(o, "stage_mb", base.stageMb()), GsonHelper.getAsDouble(o, "hot_factor", base.hotFactor()),
                GsonHelper.getAsInt(o, "source_mb", base.sourceMb()));
    }
}
