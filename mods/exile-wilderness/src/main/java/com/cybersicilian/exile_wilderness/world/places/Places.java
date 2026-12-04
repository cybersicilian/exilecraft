package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.DiscoveryXp;
import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.NameBook;
import com.cybersicilian.exile_wilderness.world.drainage.Drainage;
import com.cybersicilian.exile_wilderness.world.gazetteer.RegionTowns;
import com.cybersicilian.exile_wilderness.geo.Voices;
import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import com.cybersicilian.exile_wilderness.world.sky.Welkin;
import com.cybersicilian.exile_wilderness.world.sky.WelkinGenerator;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiFunction;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.fml.InterModComms;
import net.neoforged.fml.event.lifecycle.InterModEnqueueEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * The overworld's named geography, in the game: reads the voices and the tuning (data/exile_wilderness/geography/)
 * when the overworld loads, and makes one Geography per ring-wrapped biome source on first use, from worldgen, a
 * player's walk or a command alike. Every name is drawn from the seed and claimed in one register for the whole
 * server (NameBook), saved with the world (NameLedger), so no two places share a name and none changes on a restart.
 */
public final class Places {
    static final ResourceLocation VOICES = ExileWilderness.id("geography/voices.json");
    static final ResourceLocation CONFIG = ExileWilderness.id("geography/overworld.json");

    private static volatile Voices voices;
    private static volatile Geography.Config config;
    private static volatile DiscoveryXp discoveryXp;
    /** The character levels each ring's regions are meant for. */
    private static volatile com.cybersicilian.exile_wilderness.geo.AreaLevels levels = com.cybersicilian.exile_wilderness.geo.AreaLevels.NONE;

    /** The levels a ring's regions are recommended for, or null. */
    public static com.cybersicilian.exile_wilderness.geo.AreaLevels.Band levels(String ring) { return levels.of(ring); }
    private static final Map<RingBiomeSource, Geography> BY_SOURCE = new WeakHashMap<>();
    /** The server's register of place names: every geography, landmark and town claims its name here. */
    private static final NameBook NAMES = new NameBook();
    /** The founded towns' names (NameBook.key), read on the server thread: no new place takes one. */
    private static volatile Set<String> towns = Set.of();
    /**
     * Where the naming work runs (region builds, river traces, map lettering, the places command): two low-priority
     * threads of its own. Not Minecraft's worker pool: chunk generation runs there, and vanilla's map drawing waits
     * on chunks on the server thread, so seconds-long traces there stalled the server for minutes (atlas tour,
     * 2026-11-29).
     */
    private static final ExecutorService WORK = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "Exile-Places");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    public static Executor work() {
        return WORK;
    }

    private Places() {
    }

    /** The server's register of place names, for namers outside the geography (landmarks, capitals). */
    public static NameBook names() {
        return NAMES;
    }

    /** Reads the founded towns' names, so no place drawn after takes one (Exile Commons keeps the towns). */
    public static void onServerStarted(ServerStartedEvent event) {
        refreshTowns(event.getServer());
    }

    private static void refreshTowns(MinecraftServer server) {
        towns = RegionTowns.founded(server).stream().map(t -> NameBook.key(t.name())).collect(Collectors.toUnmodifiableSet());
    }

    public static void onLevelLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        MinecraftServer server = level.getServer();
        try {
            JsonObject cfg = read(server, CONFIG);
            JsonObject v = read(server, VOICES);
            if (cfg == null || v == null) {
                ExileWilderness.LOGGER.warn("No {} or {}: the overworld's geography is unnamed.", CONFIG, VOICES);
                return;
            }
            voices = Voices.parse(v, cfg.getAsJsonObject("ring_voices"), PeopleWords.SOURCE);
            config = Geography.Config.parse(cfg);
            levels = com.cybersicilian.exile_wilderness.geo.AreaLevels.parse(cfg.getAsJsonObject("ring_levels"));
            Discoveries.reset();
            NameLedger.attach(level, NAMES);
            // A privileged place's name is held before anything is drawn, and again over a saved register in which a
            // generated place had drawn it (that place draws again): docs/grove-of-einhar.md.
            PrivilegedPlaces.load(server.getResourceManager())
                    .forEach(p -> NAMES.reserve(p.owner(), p.name()));
            NAMES.takenElsewhere(n -> towns.contains(NameBook.key(n)));
            CaveDiscovery.load(read(server, CaveDiscovery.DATA));
            discoveryXp = cfg.has("discovery_xp") ? DiscoveryXp.parse(cfg.getAsJsonObject("discovery_xp")) : null;
            synchronized (BY_SOURCE) {
                BY_SOURCE.clear();
            }
        } catch (Exception ex) {
            ExileWilderness.LOGGER.error("Can't read the geography data: the overworld's geography is unnamed.", ex);
        }
    }

    private static JsonObject read(MinecraftServer server, ResourceLocation id) throws Exception {
        Optional<Resource> res = server.getResourceManager().getResource(id);
        if (res.isEmpty()) {
            return null;
        }
        try (Reader r = res.get().openAsReader()) {
            return JsonParser.parseReader(r).getAsJsonObject();
        }
    }

    /** The geography of a generator whose biomes are laid out in rings, or null (another dimension, no data). */
    public static Geography of(ChunkGenerator generator, RandomState random, LevelHeightAccessor heights) {
        if (!(generator.getBiomeSource() instanceof RingBiomeSource rings) || rings.layout() == null
                || voices == null || config == null) {
            return null;
        }
        synchronized (BY_SOURCE) {
            return BY_SOURCE.computeIfAbsent(rings, r -> new Geography(r.seed(), r.layout(),
                    new LevelTerrain(generator, random,
                            LevelHeightAccessor.create(heights.getMinBuildHeight(), heights.getHeight())), voices, config, WORK,
                    Drainage::watercourses, NAMES));
        }
    }

    /** The rule for Exploration XP from finding places, or null without the data. */
    public static DiscoveryXp discoveryXp() {
        return discoveryXp;
    }

    public static Geography of(ServerLevel level) {
        return of(level.getChunkSource().getGenerator(), level.getChunkSource().randomState(), level);
    }

    /**
     * The geography under a place: the level's own, or for a level that lies 1:1 over the overworld's map and has
     * none of its own (the Welkin above the clouds), the overworld's. A summit over the clouds is the top of a
     * mountain the overworld names. Null when there is none.
     */
    public static Geography under(ChunkGenerator generator, RandomState random, LevelHeightAccessor heights) {
        Geography own = of(generator, random, heights);
        return own != null || !(generator instanceof WelkinGenerator) ? own : overworld();
    }

    /** As {@link #under(ChunkGenerator, RandomState, LevelHeightAccessor)}, for a live level. */
    public static Geography under(ServerLevel level) {
        Geography own = of(level);
        return own != null || level.dimension() != Welkin.LEVEL ? own : of(level.getServer().overworld());
    }

    private static Geography overworld() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server == null ? null : of(server.overworld());
    }

    /**
     * A settlement's names at a position, best first: from the village it stands in (named at the village's start,
     * so every caller inside it agrees) or else from the position. Called on the server thread (Exile Commons names
     * a town on a tick), so it never waits: empty when the level has no geography or while the names are still being
     * worked out (a player entering the village starts that work), and the caller picks a name of its own. The first
     * name is claimed for the town in the register, so no place drawn later takes it.
     */
    public static List<String> settlementNames(ServerLevel level, BlockPos near) {
        Geography g = of(level);
        if (g == null) {
            return List.of();
        }
        BlockPos at = villageAnchor(level, near);
        List<String> names = g.settlementNamesNow(at.getX(), at.getZ());
        if (names.isEmpty()) {
            return names;
        }
        String held = NAMES.claim(Geography.townOwner(at.getX(), at.getZ()),
                roll -> new NameBook.Named("", names.get(Math.min(roll, names.size() - 1)))).name();
        List<String> out = new ArrayList<>(List.of(held));
        names.stream().filter(n -> !n.equals(held)).forEach(out::add);
        return out;
    }

    /** The centre of the village whose pieces hold this position, or the position itself. */
    static BlockPos villageAnchor(ServerLevel level, BlockPos near) {
        StructureStart start = level.structureManager().getStructureWithPieceAt(near, StructureTags.VILLAGE);
        return start.isValid() ? start.getChunkPos().getMiddleBlockPosition(near.getY()) : near;
    }

    /**
     * Offers Exile Commons the settlement namer, so a town founded from a village takes the name its place gives
     * (Ashford on the Ashbourne) instead of a random one. IMC keeps the two mods free of each other at compile time.
     * Installs the overworld's regions as the realm history's lands (#1421).
     */
    public static void enqueueImc(InterModEnqueueEvent event) {
        ExileServices.installLands(new RealmSurveyor());
        InterModComms.sendTo("exile_commons", "settlement_names",
                () -> (BiFunction<ServerLevel, BlockPos, List<String>>) Places::settlementNames);
    }
}
