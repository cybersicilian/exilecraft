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
import java.util.concurrent.Executors;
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
    private static final int WORKERS = Integer.getInteger("exile.wayworks.workers", 2);
    private static final int PREFETCH_RADIUS = Integer.getInteger("exile.wayworks.prefetch", 640);
    private static final long TIMEOUT_SECONDS = 90;
    private static final String DIR = "wayworks_live";

    @Nullable
    private static volatile LiveTowns active;

    private final Path root, python, generated;
    private final ExecutorService pool;
    private final Map<String, CompletableFuture<Boolean>> wanted = new ConcurrentHashMap<>();
    private final ThreadLocal<Map<String, Helper>> helpers = ThreadLocal.withInitial(java.util.HashMap::new);
    private int tick;

    private LiveTowns(Path root, Path python, Path generated) {
        this.root = root;
        this.python = python;
        this.generated = generated;
        this.pool = Executors.newFixedThreadPool(WORKERS, r -> {
            Thread t = new Thread(r, "Wayworks-Towns");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            return t;
        });
    }

    /** Starts the helper for a hosted world when one is installed; else the library serves. */
    @SubscribeEvent
    public static void onStarted(ServerStartedEvent e) {
        MinecraftServer server = e.getServer();
        Optional<Path> found = find(server);
        if (found.isEmpty()) {
            ExileWilderness.LOGGER.info("No Wayworks helper on this host: towns come from the compiled library");
            return;
        }
        Path root = found.get();
        Path generated = server.getWorldPath(LevelResource.GENERATED_DIR).resolve("exile_command/structures/" + DIR);
        LiveTowns live = new LiveTowns(root, python(root), generated);
        active = live;
        WayworksTowns.install(live);
        ExileWilderness.LOGGER.info("Wayworks plans towns as the world is explored, with the helper at {}", root);
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent e) {
        LiveTowns live = active;
        active = null;
        WayworksTowns.install((size, tradition, seed, wait) -> Optional.empty());
        if (live != null) live.pool.shutdownNow();
    }

    /** Every five seconds, asks for the towns on levelled sites near each player. */
    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post e) {
        LiveTowns live = active;
        if (live == null || ++live.tick % 100 != 0) return;
        ServerLevel level = e.getServer().overworld();
        SitePads pads = WayworksGenerator.pads(level.getChunkSource().getGenerator());
        if (pads == null) return;
        long worldSeed = level.getSeed();
        for (ServerPlayer player : level.players()) {
            for (SitePads.Pad p : pads.towns(player.getBlockX(), player.getBlockZ(), PREFETCH_RADIUS)) {
                live.want(p.town, WayworksTowns.tradition(worldSeed, p.x, p.z), WayworksTowns.seed(worldSeed, p.x >> 4, p.z >> 4));
            }
        }
    }

    @Override
    public Optional<ResourceLocation> town(String size, String tradition, long seed, long waitMillis) {
        String name = name(size, tradition, seed);
        if (Files.isRegularFile(file(name))) return Optional.of(id(name));
        CompletableFuture<Boolean> done = want(size, tradition, seed);
        try {
            if (done.get(waitMillis, TimeUnit.MILLISECONDS)) return Optional.of(id(name));
        } catch (Exception ignored) {
            // not compiled in time, or the helper failed: the library's town stands
        }
        return Optional.empty();
    }

    private static final String TOWNS = "flight.town_worker", SITES = "flight.site_worker";

    private CompletableFuture<Boolean> want(String size, String tradition, long seed) {
        return want(name(size, tradition, seed), size + " " + tradition + " " + seed, TOWNS);
    }

    private CompletableFuture<Boolean> want(String name, String request, String module) {
        return wanted.computeIfAbsent(name, n -> Files.isRegularFile(file(n)) ? CompletableFuture.completedFuture(true)
                : CompletableFuture.supplyAsync(() -> compile(n, request, module), pool));
    }

    @Override
    public Optional<WayworksTowns.Site> site(String kind, String variant, long seed, long waitMillis) {
        String name = "site_" + kind + "_" + (variant.equals("-") ? "any" : variant) + "_" + Long.toHexString(seed);
        try {
            if (want(name, kind + " " + variant + " " + seed, SITES).get(waitMillis, TimeUnit.MILLISECONDS)) {
                int depth = Integer.parseInt(Files.readString(depthFile(name)).trim());
                return Optional.of(new WayworksTowns.Site(id(name), depth));
            }
        } catch (Exception ignored) {
            // not compiled in time, or the helper failed: the library's site stands
        }
        return Optional.empty();
    }

    /** One town or site from this thread's helper, written to the generated folder; false when it couldn't be made. */
    private boolean compile(String name, String request, String module) {
        Map<String, Helper> mine = helpers.get();
        try {
            Helper h = mine.get(module);
            if (h == null || !h.process.isAlive()) mine.put(module, h = new Helper(start(module)));
            int[] depth = module.equals(SITES) ? new int[1] : null;
            byte[] raw = h.ask(request, depth);
            if (raw.length == 0) return false;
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
            wanted.remove(name);
            return false;
        }
    }

    private Process start(String module) throws IOException {
        var builder = new ProcessBuilder(python.toString(), "-B", "-m", module)
                .directory(root.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD);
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
