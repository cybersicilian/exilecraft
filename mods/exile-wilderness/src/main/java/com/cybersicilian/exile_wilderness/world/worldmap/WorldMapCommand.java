package com.cybersicilian.exile_wilderness.world.worldmap;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.world.drainage.Drainage;
import com.cybersicilian.exile_wilderness.world.gazetteer.RegionTowns;
import com.cybersicilian.exile_wilderness.world.globe.GlobeLayers;
import com.cybersicilian.exile_wilderness.world.places.Places;
import com.cybersicilian.exile_wilderness.world.places.TerrainHeight;
import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import com.cybersicilian.exile_wilderness.world.sea.BoundarySea;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /exile_wilderness worldmap [quick] [step] [radius]: samples the level you stand in as it generates (biomes, height, rings
 * and named regions, ungenerated land included) and writes a web map, one page that opens from disk, to
 * {@code <world>/exile_worldmap/<dimension>.html} beside its data ({@code .json}). The step defaults to 16 blocks; the
 * radius to the Boundary Seas' wrapping edge, or half the world border (at most 10,000) where there is no sea. In the
 * overworld it also carries the drainage plan's streams and lakes (quick too) and maps the globe (docs/worldmap.md): the underground at true scale (cells of 8 blocks on a grid of
 * twice the step), the Undergarden, the Nether and the Core as the layers below, and the forecast structure sites and
 * the founded towns. Off the server thread, a few minutes for the whole disc. {@code quick} maps only the surface, its
 * sites and its names (no underground, no layers below): a fraction of the time, for checking the land and the sites.
 */
public final class WorldMapCommand {
    private static final AtomicBoolean RUNNING = new AtomicBoolean();

    private WorldMapCommand() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("exile_wilderness").requires(s -> s.hasPermission(2))
                .then(Commands.literal("worldmap")
                        .executes(ctx -> export(ctx.getSource(), 16, 0, false))
                        .then(Commands.literal("probe").executes(ctx -> probe(ctx.getSource())))
                        .then(Commands.literal("quick").executes(ctx -> export(ctx.getSource(), 16, 0, true))
                                .then(sized(true)))
                        .then(sized(false))));
    }

    /** {@code <step> [radius]}, the full map or the quick one. */
    private static ArgumentBuilder<CommandSourceStack, ?> sized(boolean quick) {
        return Commands.argument("step", IntegerArgumentType.integer(4, 128))
                .executes(ctx -> export(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "step"), 0, quick))
                .then(Commands.argument("radius", IntegerArgumentType.integer(256, 30000))
                        .executes(ctx -> export(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "step"),
                                IntegerArgumentType.getInteger(ctx, "radius"), quick)));
    }

    /** A layer of the globe under the crust (docs/globe.md), outermost first. */
    private record Shell(String name, ResourceKey<Level> dimension) {
    }

    private static final List<Shell> SHELLS = List.of(new Shell("Mantle", GlobeLayers.UNDERGARDEN),
            new Shell("Outer core", Level.NETHER), new Shell("Inner core", GlobeLayers.CORE));

    /** A lower layer's inputs, taken on the server thread. */
    private record Lower(Shell shell, WorldMapSampler sampler, double scale, int disc, int seaLevel, int minY, int maxY,
                         boolean ceiling) {
    }

    private static int export(CommandSourceStack src, int step, int radiusArg, boolean quick) {
        if (!RUNNING.compareAndSet(false, true)) {
            src.sendFailure(Component.literal("A world map is already being made."));
            return 0;
        }
        ServerLevel level = src.getLevel();
        MinecraftServer server = level.getServer();
        RingBiomeSource rings = level.getChunkSource().getGenerator().getBiomeSource() instanceof RingBiomeSource r ? r : null;
        BoundarySea sea = rings == null ? BoundarySea.NONE : rings.sea();
        // The land's radius; with the Boundary Seas the map runs on to the south pole, the rim (docs/globe.md).
        int border = sea.on() ? sea.radius() : (int) Math.min(10_000, level.getWorldBorder().getSize() / 2);
        int radius = radiusArg > 0 ? radiusArg : sea.on() ? sea.half() : border;
        WorldMapBiomes biomes = new WorldMapBiomes();
        Geography geography = Places.of(level);
        WorldMapSampler.Source source = source(level, geography);
        WorldMapSampler sampler = new WorldMapSampler(source, step, radius, biomes);
        // The overworld carries the globe: its underground, the layers below, and the sites on it. Quick keeps the sites
        // and drops the underground and the layers below, which take most of the time.
        boolean globe = level.dimension() == Level.OVERWORLD;
        WorldMapVolume volume = globe && !quick ? new WorldMapVolume(source, 2 * step, radius, 8, 32, biomes) : null;
        WorldMapPlaces places = globe ? new WorldMapPlaces(level.getChunkSource().getGeneratorState(), source, radius,
                level.registryAccess(), server.getStructureManager()) : null;
        List<RegionTowns.Founded> towns = globe ? RegionTowns.founded(server).stream()
                .filter(t -> t.dimension().equals(level.dimension().location().toString())).toList() : List.of();
        List<Lower> lower = new ArrayList<>();
        for (Shell shell : globe && !quick ? SHELLS : List.<Shell>of()) {
            ServerLevel l = server.getLevel(shell.dimension());
            if (l == null) {
                continue;
            }
            // Each layer is a sphere of its own round the same centre, its disc its pole distance: the crust's over the
            // layer's scale (Undergarden 2,505, Nether 1,252, Core 626).
            int disc = sea.on() ? (int) Math.round(sea.pole() / l.dimensionType().coordinateScale())
                    : (int) Math.min(border, l.getWorldBorder().getSize() / 2);
            if (!sea.on() && shell.dimension() == GlobeLayers.CORE && disc >= border) {
                disc = (int) GlobeLayers.CORE_RADIUS;
            }
            // About as many samples across as the crust's, so each layer reads as sharply on its smaller sphere.
            int layerStep = Math.max(1, Math.round(disc * (float) step / radius));
            lower.add(new Lower(shell, new WorldMapSampler(source(l, null), layerStep, disc, biomes),
                    1 / l.dimensionType().coordinateScale(), disc, l.getSeaLevel(), l.getMinBuildHeight(),
                    l.getMaxBuildHeight(), l.dimensionType().hasCeiling()));
        }
        String dim = level.dimension().location().toString();
        String name = dim.replace(':', '_').replace('/', '_');
        Path dir = server.getWorldPath(LevelResource.ROOT).resolve("exile_worldmap");
        long seed = level.getSeed();
        int seaLevel = level.getSeaLevel();
        int minY = level.getMinBuildHeight();
        int maxY = level.getMaxBuildHeight();
        // All but two cores: the map is an operator's tool run on a quiet server (pause pregeneration first).
        int threads = Math.max(2, Math.min(16, Runtime.getRuntime().availableProcessors() - 2));
        say(src, "Making the " + (quick ? "quick " : "") + "world map of " + dim + ": " + sampler.size() + " by "
                + sampler.size() + " samples, " + step + " blocks apart" + (!globe ? "" : quick ? ", with its sites"
                : ", with its underground, " + lower.size() + " layers below and its sites")
                + ", on " + threads + " threads...");
        Consumer<String> progress = line -> server.execute(() -> say(src, line));
        CompletableFuture.supplyAsync(() -> {
            long t0 = System.currentTimeMillis();
            ExecutorService pool = WorldMapJobs.pool(threads);
            try {
                WorldMapSampler.Result top = sampler.run(pool, "surface", progress);
                // The pack's own streams and lakes, from the drainage plan (#1627); null where there is none.
                WorldMapWater.Result water = null;
                if (globe) {
                    Drainage.await(level);
                    Drainage.Planned drained = Drainage.now();
                    water = drained == null ? null : WorldMapWater.run(pool, drained, top, seaLevel, progress);
                }
                WorldMapVolume.Result under = volume == null ? null : volume.run(pool, progress);
                List<WorldMapPage.Layer> layers = new ArrayList<>();
                for (Lower l : lower) {
                    WorldMapSampler.Result r = l.sampler().run(pool, l.shell().name().toLowerCase(Locale.ROOT), progress);
                    layers.add(new WorldMapPage.Layer(l.shell().name(), l.shell().dimension().location().toString(),
                            l.scale(), l.disc(), l.seaLevel(), l.minY(), l.maxY(), l.ceiling(), r));
                }
                WorldMapPlaces.Result sites = places == null ? null : places.run(pool, top, towns, progress);
                WorldMapNames.Result names = geography == null ? null : WorldMapNames.run(geography, radius, pool, progress);
                if (sites != null) {
                    int n = sites.at().length / 3;
                    progress.accept("World map: " + n + " sites forecast, " + sites.kinds().size() + " kinds, "
                            + sites.towns().size() + " towns" + (sites.skipped().isEmpty() ? "" : "; left out "
                            + sites.skipped()));
                }
                progress.accept("World map: writing");
                return WorldMapPage.write(WorldMapPage.json(new WorldMapPage.Top(top, dim, seed, seaLevel, minY, maxY,
                        border, rings == null ? null : rings.layout(), sea), layers, biomes.all(), under, sites,
                        names, water, System.currentTimeMillis() - t0), dir, name);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            } finally {
                pool.shutdownNow();
            }
        }).whenComplete((page, error) -> server.execute(() -> {
            RUNNING.set(false);
            if (error != null) {
                ExileWilderness.LOGGER.error("World map: couldn't make it", error);
                src.sendFailure(Component.literal("Couldn't make the world map: " + error.getMessage()));
                return;
            }
            ExileWilderness.LOGGER.info("World map: wrote {}", page.toAbsolutePath());
            src.sendSuccess(() -> Component.literal("World map written: " + page.toAbsolutePath())
                    .withStyle(Style.EMPTY.withUnderlined(true)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_FILE, page.toAbsolutePath().toString()))), true);
        }));
        return 1;
    }

    private static WorldMapSampler.Source source(ServerLevel level, @Nullable Geography geography) {
        return new WorldMapSampler.Source(level.getChunkSource().getGenerator(), level.getChunkSource().randomState(),
                LevelHeightAccessor.create(level.getMinBuildHeight(), level.getHeight()), level.getWorldBorder(),
                level.dimensionType().hasCeiling(), geography);
    }

    /**
     * Checks TerrainHeight against the generator's own getBaseHeight on random land columns: how often they agree and
     * how long each takes, so a change to either shows in numbers.
     */
    private static int probe(CommandSourceStack src) {
        ServerLevel level = src.getLevel();
        MinecraftServer server = level.getServer();
        ChunkGenerator gen = level.getChunkSource().getGenerator();
        RandomState random = level.getChunkSource().randomState();
        LevelHeightAccessor heights = LevelHeightAccessor.create(level.getMinBuildHeight(), level.getHeight());
        TerrainHeight fast = new TerrainHeight(gen, random, heights);
        int n = 4000;
        int reach = (int) Math.min(10_000, level.getWorldBorder().getSize() / 2);
        Random pick = new Random(level.getSeed());
        int[] xs = new int[n];
        int[] zs = new int[n];
        for (int i = 0; i < n; i++) {
            double r = reach * Math.sqrt(pick.nextDouble());
            double a = pick.nextDouble() * 2 * Math.PI;
            xs[i] = (int) (r * Math.cos(a));
            zs[i] = (int) (r * Math.sin(a));
        }
        say(src, "Height probe: " + n + " land columns, both ways...");
        CompletableFuture.runAsync(() -> {
            int[] a = new int[n];
            int[] b = new int[n];
            long t0 = System.nanoTime();
            IntStream.range(0, n).parallel().forEach(i -> a[i] = fast.at(xs[i], zs[i]));
            long t1 = System.nanoTime();
            IntStream.range(0, n).parallel().forEach(i -> b[i] = gen.getBaseHeight(xs[i], zs[i],
                    Heightmap.Types.OCEAN_FLOOR_WG, heights, random));
            long t2 = System.nanoTime();
            int same = 0;
            int near = 0;
            int worst = 0;
            int at = 0;
            for (int i = 0; i < n; i++) {
                int d = Math.abs(a[i] - b[i]);
                same += d == 0 ? 1 : 0;
                near += d <= 1 ? 1 : 0;
                if (d > worst) {
                    worst = d;
                    at = i;
                }
            }
            String line = String.format(Locale.ROOT, "Height probe: %.1f%% the same, %.1f%% within a block, worst %d off at "
                    + "(%d, %d); TerrainHeight %.0f µs a column, getBaseHeight %.0f µs (%.1fx)", 100.0 * same / n,
                    100.0 * near / n, worst, xs[at], zs[at], (t1 - t0) / 1e3 / n, (t2 - t1) / 1e3 / n,
                    (double) (t2 - t1) / Math.max(1, t1 - t0));
            server.execute(() -> say(src, line));
        });
        return 1;
    }

    private static void say(CommandSourceStack src, String line) {
        ExileWilderness.LOGGER.info(line);
        src.sendSuccess(() -> Component.literal(line), false);
    }
}
