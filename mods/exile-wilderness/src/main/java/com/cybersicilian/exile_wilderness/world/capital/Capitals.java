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
    /**
     * Styles that are not capitals: a quarter another structure lays through {@link #lay}
     * ({@code data/<ns>/exile/quarters/<id>.json}; Olsyippius's city, Thanok's warrens and Gilded Hall). The same
     * format, kept apart so nothing that walks the capitals takes one for a capital.
     */
    private static volatile Map<String, CityStyle> quarters = Map.of();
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
        event.addListener(new Quarters());
    }

    /** Loads the quarters' styles ({@code exile/quarters}). */
    private static final class Quarters extends SimpleJsonResourceReloadListener {
        Quarters() {
            super(new com.google.gson.Gson(), "exile/quarters");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            Map<String, CityStyle> out = new HashMap<>();
            files.forEach((id, json) -> {
                try {
                    out.put(id.getPath(), CityStyle.parse(id.getPath(), json));
                } catch (RuntimeException e) {
                    LOG.error("Quarter style {} is malformed: {}", id, e.getMessage());
                }
            });
            quarters = Map.copyOf(out);
            synchronized (PLANS) {
                PLANS.clear();
            }
            LOG.info("Loaded {} quarter styles", out.size());
        }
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
        CityStyle s = styles.get(id);
        return s != null ? s : quarters.get(id);
    }

    /**
     * Lays a style's city for another structure's piece (#2265, #2267): Olsyippius's terraces on its stack, Thanok's
     * warrens and Gilded Hall in their cavern. The same ground, wall, buildings, rooms and people as a capital's, on
     * ground the caller has made ({@code origin}: the city's middle, where you stand), clipped to {@code box}, with no
     * skirt into the land and no designed templates. Nothing for an unknown style.
     */
    public static void lay(net.minecraft.world.level.WorldGenLevel level,
                           net.minecraft.world.level.levelgen.structure.BoundingBox box,
                           net.minecraft.core.BlockPos origin, String style, long seed) {
        CityPlan plan = plan(style, seed);
        if (plan == null) {
            return;
        }
        CityCanvas canvas = new CityCanvas(level, box, origin, seed, null);
        CityGround.lay(canvas, plan, false);
        CityWalls.raise(canvas, plan);
        plan.buildings().stream().filter(b -> !b.kind().templated())
                .forEach(b -> new CityMason(canvas.lift(b.floorY()), plan).build(b));
        plan.buildings().stream().filter(b -> !b.kind().templated())
                .forEach(b -> new CityInterior(canvas.lift(b.floorY()), plan).furnish(b));
    }

    /** The plan {@link #lay} draws, for a caller that builds on it (the shaft under the Gilded Hall's winch). */
    public static CityPlan planOf(String style, long seed) {
        return plan(style, seed);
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
