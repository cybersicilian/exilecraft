package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_core.world.RunningWater;
import com.cybersicilian.exile_core.world.WaterPlan;
import com.cybersicilian.exile_core.world.prep.WorldPrep;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.WaterBody;
import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageConfig;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageGrid;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import com.cybersicilian.exile_wilderness.geo.drainage.LavaChannel;
import com.cybersicilian.exile_wilderness.geo.drainage.Reach;
import com.cybersicilian.exile_wilderness.geo.drainage.Watercourses;
import com.cybersicilian.exile_wilderness.world.globe.Globes;
import com.cybersicilian.exile_wilderness.world.rings.RingInstaller;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ForkJoinPool;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The overworld's water, from one plan (docs/worldgen.md, "Water"; Ian, 2026-12-01: "all bodies of water ultimately
 * connect and flow out into the boundary sea, though streams are allowed to go underground"). The plan is read from
 * the terrain noise on the first chunk that asks (the asker waits; the reading is cached in the level, so only a
 * world's first start pays), then {@link DrainageFeature} carves each chunk's share and {@link Currents} carries what
 * floats downstream. Streams, lakes, their outlets and the underground runs are all Exile Wilderness's own; it took
 * Streams Reflowing's place in the pack.
 */
public final class Drainage {
    static final ResourceLocation CONFIG = ExileWilderness.id("drainage/overworld.json");
    /** Bump when the plan reads the land differently, so cached readings are dropped. */
    private static final int VERSION = 5; // 2: the surface from the final density; 3: flat_cache at y = 0, as chunk fill;
    // 4: interpolated between the noise cells' corners, as chunk fill (#1619); 5: a cell's ground is its lowest sample (#1620)
    /**
     * Columns per side of the square each cell's ground is sampled on; the cell takes the lowest (#1620). In jagged
     * peaks one column's ground strays tens of blocks from its cell's hollows, and the plan then finds basins the land
     * doesn't have; the lowest of a few is where water would actually stand. The centre is read the long way and the
     * rest searched from it ({@link LandSurface#surfaceNear}), so smooth land pays a handful of readings each (#1619).
     */
    private static final int SAMPLE = 3;

    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, ExileWilderness.MODID);
    public static final DeferredHolder<Feature<?>, DrainageFeature> FEATURE = FEATURES.register("drainage", DrainageFeature::new);

    /** The overworld's plan drawn at block scale, with how it was had. */
    public record Planned(Channel channel, Watercourses courses, DrainageConfig config, long millis, boolean cached,
                          LavaChannel lava) {
        public DrainagePlan plan() {
            return channel.plan();
        }
    }

    /** The read, as a stage of making the world (the loading screen counts its cells). */
    static final WorldPrep.Stage READ = WorldPrep.declare("exile_wilderness:drainage", 35, 60, "Reading the land for rivers and lakes");

    private static final Object LOCK = new Object();
    private static volatile CompletableFuture<Optional<Planned>> pending;
    private static volatile DrainageCache cache;

    private Drainage() {
    }

    public static void register(IEventBus modBus) {
        FEATURES.register(modBus);
        NeoForge.EVENT_BUS.addListener(Drainage::onLevelLoad);
        NeoForge.EVENT_BUS.addListener(Drainage::onStarted);
        // Every level is made and wired by then, so the read starts as soon as it can and runs beside the spawn's
        // early generation instead of waiting for the first chunk to want its water.
        WorldPrep.beforeSpawn(server -> {
            ServerLevel overworld = server.overworld();
            if (overworld != null) {
                start(overworld);
            }
        });
        NeoForge.EVENT_BUS.addListener(Drainage::onStopped);
        NeoForge.EVENT_BUS.addListener(Currents::onEntityTick);
        WaterLife.init();   // fish for the plan's streams and lakes
        NeoForge.EVENT_BUS.addListener(DrainageCommands::register);
        NeoForge.EVENT_BUS.addListener(DrainageBench::register);
        RunningWater.register(Drainage::running);
        WaterPlan.register(Drainage::planned);
    }

    /**
     * Core's level-free question (#2752, a settlement's site): the plan's water at an overworld column, read while
     * structures are placed, before the plan is painted. No plan yet: unknown, and the asker reads the noise alone.
     */
    private static WaterPlan.Kind planned(int x, int z) {
        Watercourses w = watercourses();
        if (w == null) return WaterPlan.Kind.UNKNOWN;
        Watercourses.Ref r = w.at(x, z, 0);
        if (r == null) return WaterPlan.Kind.NONE;
        return switch (r.kind()) {
            case STREAM -> WaterPlan.Kind.STREAM;
            case RIVER -> WaterPlan.Kind.RIVER;
            default -> WaterPlan.Kind.LAKE;
        };
    }

    /** How near a planned course a place must be to stand in it: a weir across a stream sits on its bank cells too. */
    private static final int RUNNING_MARGIN = 3;

    /**
     * Core's question (#2598, the fish weir): does the water at pos run? A planned stream or river within
     * {@link #RUNNING_MARGIN} runs; a lake, the sea or no planned water is still. Outside the overworld, or with no plan
     * yet, Core reads the water itself.
     */
    private static RunningWater.Answer running(ServerLevel level, BlockPos pos) {
        Watercourses w = level.dimension() == Level.OVERWORLD ? watercourses() : null;
        if (w == null) return RunningWater.Answer.UNKNOWN;
        Watercourses.Ref r = w.at(pos.getX(), pos.getZ(), RUNNING_MARGIN);
        boolean runs = r != null && (r.kind() == WaterBody.Kind.STREAM || r.kind() == WaterBody.Kind.RIVER);
        return runs ? RunningWater.Answer.RUNNING : RunningWater.Answer.STILL;
    }

    private static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            cache = level.getDataStorage().computeIfAbsent(DrainageCache.FACTORY, DrainageCache.NAME);
        }
    }

    /** Nothing generated before the server came up (an old world): start the plan now, off the server thread. */
    private static void onStarted(ServerStartedEvent event) {
        ServerLevel level = event.getServer().overworld();
        if (level != null) {
            start(level);
        }
    }

    private static void onStopped(ServerStoppedEvent event) {
        synchronized (LOCK) {
            pending = null;
            cache = null;
        }
    }

    /** The overworld's plan, worked out on the first ask (the asker waits); null when drainage is off. */
    static Planned plan(ServerLevel level) {
        return start(level).join().orElse(null);
    }

    /**
     * Whether the plan's water, or a valley side it cuts down ({@link Banks}), comes within {@code reach} blocks of
     * column (x, z). The carve runs last of every feature, so whatever stands there before it is cut from under: a
     * landform placed there was left hanging over the gorge (Ian, 2026-12-12: "floating shit over rivers"). False with
     * no plan (another dimension, drainage off).
     */
    public static boolean nearWater(ServerLevel level, int x, int z, int reach) {
        if (level.dimension() != Level.OVERWORLD) {
            return false;
        }
        Planned planned = plan(level);
        if (planned == null) {
            return false;
        }
        int pad = reach + Reach.BANK + 1; // the box reaches a bank's width past the footprint, so its banks are drawn
        Channel.Columns cols = planned.channel().paint(x - pad, z - pad, 2 * pad + 1, 2 * pad + 1);
        for (int dz = -reach; dz <= reach; dz++) {
            for (int dx = -reach; dx <= reach; dx++) {
                if (dx * dx + dz * dz > reach * reach) {
                    continue;
                }
                int k = cols.index(x + dx, z + dz);
                if (k >= 0 && (cols.level[k] != DrainagePlan.DRY || cols.lake[k] != DrainagePlan.DRY
                        || cols.bank[k] != DrainagePlan.DRY)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Waits for the overworld's plan, off the server thread. */
    public static void await(ServerLevel level) {
        start(level).join();
    }

    /** The plan if it is ready, without waiting; null while it is worked out or when drainage is off. */
    public static Planned now() {
        CompletableFuture<Optional<Planned>> f = pending;
        return f != null && f.isDone() && !f.isCompletedExceptionally() ? f.join().orElse(null) : null;
    }

    /** The plan's streams and lakes as bodies to name (the place index asks), or null while there is no plan. */
    public static Watercourses watercourses() {
        Planned p = now();
        return p == null ? null : p.courses();
    }

    /** True once a plan has been asked for and is still being worked out. */
    static boolean working() {
        CompletableFuture<Optional<Planned>> f = pending;
        return f != null && !f.isDone();
    }

    private static CompletableFuture<Optional<Planned>> start(ServerLevel level) {
        CompletableFuture<Optional<Planned>> f = pending;
        if (f != null) {
            return f;
        }
        synchronized (LOCK) {
            if (pending == null) {
                pending = CompletableFuture.supplyAsync(() -> compute(level), command -> {
                    Thread t = new Thread(command, "Exile Wilderness drainage");
                    t.setDaemon(true);
                    t.start();
                });
            }
            return pending;
        }
    }

    private static Optional<Planned> compute(ServerLevel level) {
        long t0 = System.nanoTime();
        try {
            MinecraftServer server = level.getServer();
            String text = configText(server);
            DrainageConfig config = text == null ? DrainageConfig.DEFAULT
                    : DrainageConfig.parse(JsonParser.parseString(text).getAsJsonObject());
            int radius = RingInstaller.borderRadius();
            if (!config.enabled() || radius <= 0) {
                ExileWilderness.LOGGER.info("Drainage: off ({}).", radius <= 0 ? "the overworld has no rings" : "disabled in " + CONFIG);
                return Optional.empty();
            }
            long seed = server.getWorldData().worldGenOptions().seed();
            ChunkGenerator generator = level.getChunkSource().getGenerator();
            RandomState random = level.getChunkSource().randomState();
            LandSurface land = LandSurface.of(generator, random, level);
            // Read as the sphere's map, so rain counts the ground each cell stands for (#1616).
            DrainageGrid grid = DrainageGrid.around(radius, config.cell(), generator.getSeaLevel(), 2)
                    .onSphere(Globes.radius(Level.OVERWORLD));
            long key = key(seed, text, grid, land);
            DrainageCache c = cache;
            float[] rain;
            boolean cached = c != null && c.holds(key, grid.cells());
            READ.begin(cached ? 0 : grid.cells());
            if (cached) {
                READ.detail(Component.literal("Kept with the world from its first start"));
                System.arraycopy(c.surface(), 0, grid.surface(), 0, grid.cells());
                rain = c.rain();
            } else {
                rain = new float[grid.cells()];
                read(grid, land, rain);
                if (c != null) {
                    c.store(key, grid.surface(), rain);
                }
            }
            long read = System.nanoTime();
            DrainagePlan plan = DrainagePlan.solve(grid, rain, config);
            long ms = (System.nanoTime() - t0) / 1_000_000;
            DrainagePlan.Stats s = plan.stats;
            ExileWilderness.LOGGER.info("Drainage: {} cells of {} blocks {} in {} ms, solved in {} ms: {} stream cells, {} lakes over {} cells "
                            + "({} drain underground below their brim), {} wet cells, {} of them under {}+ blocks of ground.",
                    grid.cells(), grid.cell(), cached ? "loaded from the level" : "read from the terrain",
                    (read - t0) / 1_000_000, (System.nanoTime() - read) / 1_000_000, s.streamCells(), s.lakes(),
                    s.lakeCells(), s.sealedWaters(), s.wetCells(), s.buriedCells(), config.tunnelCover());
            READ.end();
            if (!cached) {
                Thread check = new Thread(() -> compare(grid, land), "Exile Wilderness drainage check");
                check.setDaemon(true);
                check.setPriority(Thread.MIN_PRIORITY);
                check.start(); // a log line only: the plan doesn't wait on it
            }
            // A reach samples the same column at several elevations. Share flat and 2-D
            // reads as the grid pass does. Keep probes owned by this plan, not by long-lived
            // worker threads, and retain the old point sampler for existing worlds.
            com.cybersicilian.exile_wilderness.geo.drainage.Ground ground = land::surfaceNear;
            if (com.cybersicilian.exile_core.world.gen.GradedSites.terraces(generator)) {
                java.util.concurrent.ConcurrentMap<Thread, LandSurface> probes =
                        new com.google.common.collect.MapMaker().weakKeys().makeMap();
                ground = (x,z,guess) -> probes.computeIfAbsent(Thread.currentThread(),
                        t -> land.forThread()).surfaceNear(x,z,guess);
            }
            Channel channel = new Channel(plan, seed, ground);
            Watercourses courses = Watercourses.of(channel, config.riverArea());
            ExileWilderness.LOGGER.info("Drainage: {} of the plan's {} lakes carve deep enough to be named.",
                    courses.lakeCount(), s.lakes());
            LavaChannel lava = Lava.plan(server, generator, random, channel, land, seed);
            return Optional.of(new Planned(channel, courses, config, ms, cached, lava));
        } catch (RuntimeException ex) {
            READ.end();
            ExileWilderness.LOGGER.error("Drainage: the plan failed; the overworld keeps the terrain's own water.", ex);
            return Optional.empty();
        }
    }

    /**
     * Reads every cell inside the circle (and a ring of sea past it) on all but two of the machine's cores, each with
     * its own column-cached copy of the terrain ({@link LandSurface#forThread}), counting cells off for the screen.
     */
    private static void read(DrainageGrid grid, LandSurface land, float[] rain) {
        int threads = Math.max(1, Runtime.getRuntime().availableProcessors() - 2);
        ForkJoinPool pool = new ForkJoinPool(threads);
        ThreadLocal<LandSurface> local = ThreadLocal.withInitial(land::forThread);
        try {
            pool.submit(() -> IntStream.range(0, grid.cells()).parallel().forEach(k -> {
                READ.advance(1);
                if (grid.sink(k)) {
                    grid.surface()[k] = grid.seaLevel() - 20;
                    rain[k] = 1;
                    return;
                }
                LandSurface mine = local.get();
                int x = (int) grid.centre(grid.col(k));
                int z = (int) grid.centre(grid.row(k));
                grid.surface()[k] = lowest(mine, x, z, grid.cell());
                rain[k] = mine.rain(x, z);
            })).join();
        } finally {
            pool.shutdown();
        }
    }

    /**
     * The lowest ground of a {@link #SAMPLE} x {@link #SAMPLE} square of columns spread evenly over the cell centred at
     * (x, z), read in a snake so each search starts from the column beside it.
     */
    private static int lowest(LandSurface land, int x, int z, int cell) {
        int centre = land.surface(x, z);
        if (SAMPLE <= 1) {
            return centre;
        }
        int low = centre;
        int guess = centre;
        for (int b = 0; b < SAMPLE; b++) {
            for (int s = 0; s < SAMPLE; s++) {
                int a = (b & 1) == 0 ? s : SAMPLE - 1 - s;
                int dx = (int) Math.floor((a + 0.5) * cell / SAMPLE - cell / 2.0);
                int dz = (int) Math.floor((b + 0.5) * cell / SAMPLE - cell / 2.0);
                if (dx == 0 && dz == 0) {
                    continue; // the centre, read already
                }
                guess = land.surfaceNear(x + dx, z + dz, guess);
                low = Math.min(low, guess);
            }
        }
        return low;
    }

    /** How far the smooth reading strays from the full terrain, on a few columns, for the log. */
    private static void compare(DrainageGrid grid, LandSurface land) {
        int n = 0;
        long sum = 0;
        long bias = 0;
        int worst = 0;
        int step = Math.max(1, grid.size() / 6);
        for (int j = step / 2; j < grid.size(); j += step) {
            for (int i = step / 2; i < grid.size(); i += step) {
                int k = grid.index(i, j);
                if (grid.sink(k)) {
                    continue;
                }
                int x = (int) grid.centre(i);
                int z = (int) grid.centre(j);
                int signed = land.surface(x, z) - land.baseHeight(x, z); // the centre: the grid holds the cell's lowest
                int d = Math.abs(signed);
                bias += signed;
                sum += d;
                worst = Math.max(worst, d);
                n++;
            }
        }
        if (n > 0) {
            ExileWilderness.LOGGER.info("Drainage: the reading strays from the full terrain by {} blocks on average ({} high), {} at worst, over {} columns.",
                    String.format("%.1f", (double) sum / n), String.format("%+.1f", (double) bias / n), worst, n);
        }
    }

    /** What the cached reading depends on: the seed, the config, the grid and the terrain (read at a few columns). */
    private static long key(long seed, String config, DrainageGrid grid, LandSurface land) {
        long h = seed * 31 + VERSION;
        h = h * 31 + (config == null ? 0 : config.hashCode());
        h = h * 31 + grid.cells() * 7L + grid.cell();
        for (int k = -2; k <= 2; k++) {
            int x = k * grid.radius() / 3;
            h = h * 31 + land.surface(x, -x / 2);
            h = h * 31 + Float.floatToIntBits(land.rain(x / 2, x));
        }
        return h;
    }

    private static String configText(MinecraftServer server) {
        Optional<Resource> res = server.getResourceManager().getResource(CONFIG);
        if (res.isEmpty()) {
            return null;
        }
        try (InputStream in = res.get().open()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (java.io.IOException ex) {
            ExileWilderness.LOGGER.warn("Drainage: can't read {}; using the defaults.", CONFIG, ex);
            return null;
        }
    }
}
