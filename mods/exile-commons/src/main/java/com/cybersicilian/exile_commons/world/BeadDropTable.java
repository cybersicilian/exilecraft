package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.economy.BeadDrops;
import com.cybersicilian.exile_commons.ExileCommons;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The one table of what a monster's death pays in beads (#3487), read by {@link CoinDrops}.
 * {@code data/<ns>/exile/bead_drops/*.json}:
 *
 * <pre>{@code {"acts": [12, 20, 35], "roles": {"swarm": 0.5, "common": 1, "bruiser": 5},
 *  "unlisted": {"health_per_common": 20, "min": 0.5, "max": 10}, "elite": 5, "spread": 0.3333}}</pre>
 *
 * {@code acts} is a common mob's worth in garnets at each act (index = act); {@code roles} each role's share of it
 * (the roles of Core's mob budgets); {@code unlisted} sizes a hostile mob with no role by its own health;
 * {@code elite} multiplies an elite's worth; {@code spread} is how far a kill strays either side. Files are read in
 * id order and a later one replaces the fields it names ({@code roles} are added to, key by key). A table the rules
 * refuse is logged and {@link BeadDrops#DEFAULT} stays.
 */
public final class BeadDropTable extends SimpleJsonResourceReloadListener {
    public static final BeadDropTable INSTANCE = new BeadDropTable();

    private static volatile BeadDrops.Table table = BeadDrops.DEFAULT;

    private BeadDropTable() {
        super(new Gson(), "exile/bead_drops");
    }

    public static BeadDrops.Table table() {
        return table;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        List<Long> acts = BeadDrops.DEFAULT.acts();
        Map<String, Double> roles = new LinkedHashMap<>(BeadDrops.DEFAULT.roles());
        BeadDrops.Unlisted unlisted = BeadDrops.DEFAULT.unlisted();
        double elite = BeadDrops.DEFAULT.elite();
        double spread = BeadDrops.DEFAULT.spread();
        try {
            for (var file : new TreeMap<>(files).entrySet()) {
                JsonObject o = file.getValue().getAsJsonObject();
                if (o.has("acts")) {
                    List<Long> read = new ArrayList<>();
                    o.getAsJsonArray("acts").forEach(worth -> read.add(worth.getAsLong()));
                    acts = read;
                }
                if (o.has("roles")) {
                    for (var role : o.getAsJsonObject("roles").entrySet()) {
                        if (!role.getKey().startsWith("_")) {
                            roles.put(role.getKey(), role.getValue().getAsDouble());
                        }
                    }
                }
                if (o.has("unlisted")) {
                    JsonObject u = o.getAsJsonObject("unlisted");
                    unlisted = new BeadDrops.Unlisted(u.get("health_per_common").getAsDouble(), u.get("min").getAsDouble(),
                            u.get("max").getAsDouble());
                }
                if (o.has("elite")) {
                    elite = o.get("elite").getAsDouble();
                }
                if (o.has("spread")) {
                    spread = o.get("spread").getAsDouble();
                }
            }
            table = new BeadDrops.Table(acts, roles, unlisted, elite, spread);
        } catch (RuntimeException ex) {
            ExileCommons.LOG.error("Bead drops table is invalid, keeping the built-in one: {}", ex.toString());
            table = BeadDrops.DEFAULT;
        }
    }
}
