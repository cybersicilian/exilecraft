package com.cybersicilian.exile_wilderness.world.wayworks;

import com.cybersicilian.exile_core.world.gen.WayworksTowns;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import java.util.concurrent.TimeUnit;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Wayworks' town helper, run on the host while the world is played (#3488): each settlement on a levelled site gets a
 * town planned from its own seed by Wayworks ({@code flight/town_worker.py}), compiled before its chunks need it. Every
 * few seconds the towns on levelled sites near each player are asked for; the compiled town is written to the world's
 * {@code generated} folder, where the template manager reads it (so the save keeps it after a restart, and a reload or
 * another host lays the same town). A host without the helper, or a town not compiled in time, takes the library town.
 *
 * <p>The helper is found at {@code -Dexile.wayworks.root}, {@code WAYWORKS_ROOT}, {@code <game>/wayworks} or
 * {@code ~/Documents/Projects/wayworks}: a Wayworks checkout with its {@code .venv}. {@code -Dexile.wayworks.workers}
 * (default 2) helpers run at once, each at low priority on one thread.
 */
public final class LiveTowns implements WayworksTowns.Source {
    private static final int WORKERS = Math.max(1,Integer.getInteger("exile.wayworks.workers", 2));
    private static final int PREFETCH_RADIUS = Integer.getInteger("exile.wayworks.prefetch", 640);
    private static final long TIMEOUT_SECONDS = 90;
    private static final String DIR = "wayworks_live";
    /** Wayworks' fortification builder takes seeds its JavaScript studio can hold exactly, so under 2^53. */
    private static final long FORT_SEEDS = 1L << 53;

    @Nullable
    private static volatile LiveTowns active;

    private final Path root, python, generated, log;
    private final PlanChoices choices;
    private volatile boolean ready;
    private final ExecutorService pool;
    private final Map<String, CompletableFuture<Boolean>> wanted = new ConcurrentHashMap<>();
    private final ThreadLocal<Map<String, Helper>> helpers = ThreadLocal.withInitial(java.util.HashMap::new);
    private int tick;

    private LiveTowns(Path root, Path python, Path generated, Path log) {
        this.root = root;
        this.python = python;
        this.generated = generated;
        this.log = log;
        choices = new PlanChoices(generated, ex -> ExileWilderness.LOGGER.warn("Cannot persist Wayworks fallback",ex));
        this.pool = new ThreadPoolExecutor(WORKERS,WORKERS,0,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(32),r -> {
            Thread t = new Thread(r, "Wayworks-Towns");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            return t;
        });
    }

    /** Install the reader before spawn prep. A save carries its compiled designs
     * even on a host without Python. Begin new jobs only once the server is up. */
    public static void beforeStart(ServerAboutToStartEvent event) {
        MinecraftServer server=event.getServer();
        Path root=find(server).orElse(null);
        Path generated=server.getWorldPath(LevelResource.GENERATED_DIR).resolve("exile_command/structures/"+DIR);
        active=new LiveTowns(root,root==null ? null : python(root),generated,freshLog(server));
        WayworksTowns.install(active);
    }

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent e) {
        LiveTowns live=active;
        if (live!=null && live.root!=null) {
            live.ready=true;
            ExileWilderness.LOGGER.info("Wayworks plans towns with the helper at {}",live.root);
        } else ExileWilderness.LOGGER.info("Wayworks uses saved plans and the compiled library");
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent e) {
        LiveTowns live = active;
        active = null;
        WayworksTowns.install((size, tradition, seed, wait) -> Optional.empty());
        if (live != null) {
            live.ready=false;
            live.pool.shutdownNow();
            live.wanted.values().forEach(job->job.cancel(false));
        }
    }

    /** Every five seconds, asks for the towns on levelled sites near each player. */
    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post e) {
        LiveTowns live = active;
        if (live == null || !live.ready || ++live.tick % 100 != 0) return;
        ServerLevel level = e.getServer().overworld();
        SitePads pads = WayworksGenerator.pads(level.getChunkSource().getGenerator());
        if (pads == null) return;
        long worldSeed = level.getSeed();
        for (ServerPlayer player : level.players()) {
            for (SitePads.Pad p : pads.towns(player.getBlockX(), player.getBlockZ(), PREFETCH_RADIUS)) {
                // The pad's tradition reads the land's height and biome once (#3630), as the start itself will.
                String tradition=live.traditions.computeIfAbsent(net.minecraft.world.level.ChunkPos.asLong(p.x,p.z),
                        k->WayworksTowns.tradition(level,p.x,p.z));
                long seed=WayworksTowns.seed(worldSeed,p.x>>4,p.z>>4);
                if (!live.choices.library(name(p.town,tradition,seed))) live.want(p.town,tradition,seed);
            }
        }
    }

    @Override
    public Optional<ResourceLocation> town(String size, String tradition, long seed, long waitMillis) {
        String name = name(size, tradition, seed);
        return choices.compiled(name,waitMillis,()->want(size,tradition,seed))
                ? Optional.of(id(name)) : Optional.empty();
    }

    /** Each pad's tradition by its middle, read once a session. */
    private final java.util.Map<Long,String> traditions=new java.util.concurrent.ConcurrentHashMap<>();

    private static final String TOWNS = "flight.town_worker", SITES = "flight.site_worker";
    /** The pack's own helper (resources {@code wayworks/building_worker.py}), copied beside the plans and run as a script. */
    private static final String BUILDINGS = "building_worker.py";

    @Override
    public boolean plansBuildings() {
        return ready && root != null;
    }

    /** One commissioned building (docs/commissions.md): named by all it was asked with, so the same ask is planned once. */
    @Override
    public Optional<ResourceLocation> building(String trade, String tradition, int width, int depth, long seed, String dress, long waitMillis) {
        String request = trade + " " + tradition + " " + width + " " + depth + " " + seed + (dress.isBlank() ? "" : " " + dress);
        if (!request.matches("[a-z_]+ [a-z_]+ \\d+ \\d+ -?\\d+( [a-z0-9_:/.=,]+)?")) return Optional.empty();
        String name = "building_" + trade + "_" + tradition + "_" + width + "x" + depth + "_" + Long.toHexString(seed)
                + "_" + Integer.toHexString(dress.hashCode());
        // Not through PlanChoices: a town's plan is settled once for the world's sake, a commission may simply be asked again.
        try {
            return want(name, request, BUILDINGS).get(Math.max(0, waitMillis), TimeUnit.MILLISECONDS) ? Optional.of(id(name)) : Optional.empty();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException | java.util.concurrent.CancellationException pending) {
            return Optional.empty();
        }
    }

    private CompletableFuture<Boolean> want(String size, String tradition, long seed) {
        return want(name(size, tradition, seed), size + " " + tradition + " " + seed, TOWNS);
    }

    private CompletableFuture<Boolean> want(String name, String request, String module) {
        if (Files.isRegularFile(file(name)) && (!module.equals(SITES) || Files.isRegularFile(depthFile(name))))
            return CompletableFuture.completedFuture(true);
        if (!ready) return CompletableFuture.completedFuture(false);
        try {
            var job=wanted.computeIfAbsent(name,n->CompletableFuture.supplyAsync(()->compile(n,request,module),pool));
            job.whenComplete((ok,error)->wanted.remove(name,job));
            return job;
        } catch (java.util.concurrent.RejectedExecutionException full) {
            return CompletableFuture.completedFuture(false);
        }
    }

    @Override
    public Optional<WayworksTowns.Site> site(String kind, String variant, long seed, long waitMillis) {
        String name = "site_" + kind + "_" + (variant.equals("-") ? "any" : variant) + "_" + Long.toHexString(seed);
        if (!choices.compiled(name,waitMillis,()->want(name,kind+" "+variant+" "+planSeed(kind,seed),SITES))) return Optional.empty();
        try {
            int depth=Integer.parseInt(Files.readString(depthFile(name)).trim());
            return Optional.of(new WayworksTowns.Site(id(name),depth));
        } catch (IOException | NumberFormatException badDepth) {
            ExileWilderness.LOGGER.warn("Unreadable Wayworks depth for {}",name,badDepth);
            return Optional.empty();
        }
    }

    /** The seed Wayworks plans a site from: a tower's or keep's is folded into the range its builder takes. */
    static long planSeed(String kind, long seed) {
        return kind.equals("tower") || kind.equals("keep") ? Math.floorMod(seed, FORT_SEEDS) : seed;
    }

    /** Where the helpers' own errors go: {@code logs/wayworks-helper.log}, started afresh with each server. */
    private static Path freshLog(MinecraftServer server) {
        Path log = server.getServerDirectory().resolve("logs/wayworks-helper.log").toAbsolutePath();
        try {
            Files.createDirectories(log.getParent());
            Files.deleteIfExists(log);
        } catch (IOException ex) {
            ExileWilderness.LOGGER.warn("Cannot start a fresh Wayworks helper log", ex);
        }
        return log;
    }

    /** One town or site from this thread's helper, written to the generated folder; false when it couldn't be made. */
    private boolean compile(String name, String request, String module) {
        if (!ready || choices.library(name)) return false;
        Map<String, Helper> mine = helpers.get();
        try {
            Helper h = mine.get(module);
            if (h == null || !h.process.isAlive()) mine.put(module, h = new Helper(start(module)));
            int[] depth = module.equals(SITES) ? new int[1] : null;
            byte[] raw = h.ask(request, depth);
            if (raw.length==0) {
                ExileWilderness.LOGGER.warn("Wayworks made nothing for {}, so the library plan stands in; see {}", request, log);
                return false;
            }
            if (!ready || choices.library(name)) return false;
            Path out = file(name), tmp = out.resolveSibling(name + ".tmp");
            Files.createDirectories(out.getParent());
            if (depth != null) Files.writeString(depthFile(name), Integer.toString(depth[0]));
            Files.write(tmp, raw);
            Files.move(tmp, out, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            return true;
        } catch (IOException | RuntimeException ex) {
            ExileWilderness.LOGGER.warn("Wayworks couldn't compile {}: {}", request, ex.toString());
            Helper h = mine.remove(module);
            if (h != null) h.process.destroyForcibly();
            return false;
        }
    }

    private Process start(String module) throws IOException {
        var builder = (module.endsWith(".py") ? new ProcessBuilder(python.toString(), "-B", script(module).toString())
                : new ProcessBuilder(python.toString(), "-B", "-m", module))
                .directory(root.toFile()).redirectError(ProcessBuilder.Redirect.appendTo(log.toFile()));
        for (String env : new String[]{"OPENBLAS_NUM_THREADS", "OMP_NUM_THREADS", "MKL_NUM_THREADS", "VECLIB_MAXIMUM_THREADS"}) {
            builder.environment().put(env, "1");
        }
        // The furniture mods this host has: Wayworks furnishes with them and with vanilla stand-ins otherwise.
        StringBuilder mods = new StringBuilder();
        for (String id : new String[]{"handcrafted"}) {
            if (net.neoforged.fml.ModList.get().isLoaded(id)) mods.append(mods.isEmpty() ? "" : ",").append(id);
        }
        builder.environment().put("WAYWORKS_MODS", mods.toString());
        return builder.start();
    }

    /** A helper the pack ships, copied out of the jar beside the plans each time one starts (so an update replaces it). */
    private Path script(String name) throws IOException {
        Path out = generated.resolve(name);
        try (var in = LiveTowns.class.getResourceAsStream("/wayworks/" + name)) {
            if (in == null) throw new IOException("no helper " + name + " in the jar");
            Files.createDirectories(generated);
            Files.copy(in, out, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        return out.toAbsolutePath();
    }

    /** One helper process and its pipe. */
    private record Helper(Process process, DataInputStream replies) {
        Helper(Process process) {
            this(process, new DataInputStream(process.getInputStream()));
        }

        /** The answer to one request; a site's depth goes into {@code depth} when it is given. */
        byte[] ask(String request, @Nullable int[] depth) throws IOException {
            var timer = CompletableFuture.delayedExecutor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            var pending = new java.util.concurrent.atomic.AtomicBoolean(true);
            timer.execute(() -> {
                if (pending.getAndSet(false)) process.destroyForcibly();
            });
            try {
                var out = process.getOutputStream();
                out.write((request + "\n").getBytes(StandardCharsets.US_ASCII));
                out.flush();
                int length = replies.readInt();
                if (depth != null) depth[0] = replies.readInt();
                if (length < 0 || length > 64 * 1024 * 1024) throw new IOException("bad town size " + length);
                byte[] raw = new byte[length];
                replies.readFully(raw);
                if (!pending.getAndSet(false)) throw new IOException("timed out");
                return raw;
            } finally {
                pending.set(false);
            }
        }
    }

    private static String name(String size, String tradition, long seed) {
        return size + "_" + tradition + "_" + Long.toHexString(seed);
    }

    private Path depthFile(String name) {
        return generated.resolve(name + ".depth");
    }

    private Path file(String name) {
        return generated.resolve(name + ".nbt");
    }

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("exile_command", DIR + "/" + name);
    }

    private static Optional<Path> find(MinecraftServer server) {
        String home = System.getProperty("user.home");
        String[] candidates = {System.getProperty("exile.wayworks.root"), System.getenv("WAYWORKS_ROOT"),
                server.getServerDirectory().resolve("wayworks").toString(),
                home == null ? null : home + "/Documents/Projects/wayworks"};
        for (String c : candidates) {
            if (c == null || c.isBlank()) continue;
            Path root = Path.of(c);
            if (Files.isRegularFile(root.resolve("flight/town_worker.py")) && Files.isExecutable(python(root))) return Optional.of(root);
        }
        return Optional.empty();
    }

    private static Path python(Path root) {
        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        return windows ? root.resolve(".venv/Scripts/python.exe") : root.resolve(".venv/bin/python");
    }
}
