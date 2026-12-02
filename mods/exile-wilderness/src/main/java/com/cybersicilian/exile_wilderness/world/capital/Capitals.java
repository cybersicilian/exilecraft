package com.cybersicilian.exile_wilderness.world.capital;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.city.CityPlan;
import com.cybersicilian.exile_wilderness.city.CityPlanner;
import com.cybersicilian.exile_wilderness.city.CityStyle;
import com.cybersicilian.exile_wilderness.city.Terrain;
import com.google.gson.JsonElement;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The faction capitals (docs/capitals.md): their structure type and piece, the city styles from data
 * ({@code data/<ns>/exile/capitals/<id>.json}, parsed by the pure {@link CityStyle}), and a small cache of plans. A
 * plan is a pure function of its style and seed ({@link CityPlanner}), so every chunk of a city replans the same city
 * and lays only its own share; the cache spares the replanning.
 */
public final class Capitals extends SimpleJsonResourceReloadListener {
    private static final Logger LOG = LoggerFactory.getLogger("exile_wilderness/capitals");
    static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ExileWilderness.MODID);
    static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ExileWilderness.MODID);

    public static final DeferredHolder<StructureType<?>, StructureType<CapitalStructure>> STRUCTURE =
            STRUCTURES.register("capital", () -> () -> CapitalStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE =
            PIECES.register("capital", () -> CapitalPiece::new);

    private static volatile Map<String, CityStyle> styles = Map.of();
    /** The few plans in use (a city's chunks generate near each other in time); least recently used goes first. */
    private static final Map<String, CityPlan> PLANS = new LinkedHashMap<>(8, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, CityPlan> eldest) {
            return size() > 6;
        }
    };

    private Capitals() {
        super(new com.google.gson.Gson(), "exile/capitals");
    }

    public static void register(IEventBus modBus) {
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new Capitals());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, CityStyle> out = new HashMap<>();
        files.forEach((id, json) -> {
            try {
                out.put(id.getPath(), CityStyle.parse(id.getPath(), json));
            } catch (RuntimeException e) {
                LOG.error("Capital style {} is malformed: {}", id, e.getMessage());
            }
        });
        styles = Map.copyOf(out);
        synchronized (PLANS) {
            PLANS.clear();
        }
        LOG.info("Loaded {} capital styles", out.size());
    }

    /** A style by id (the file name: settler, hollowed, starwatch), or null. */
    public static CityStyle style(String id) {
        return styles.get(id);
    }

    /** The city a style and seed make, planned once and shared by its chunks; null for an unknown style. */
    static CityPlan plan(String id, long seed) {
        CityStyle s = style(id);
        if (s == null) {
            return null;
        }
        String key = id + "@" + seed;
        synchronized (PLANS) {
            return PLANS.computeIfAbsent(key, k -> CityPlanner.plan(s, seed, Terrain.FLAT));
        }
    }
}
