package com.cybersicilian.exile_wilderness.world.worldmap;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.places.Places;
import com.cybersicilian.exile_wilderness.world.places.TerrainHeight;
import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import com.cybersicilian.exile_wilderness.world.sea.BoundarySea;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.IntStream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /exile_wilderness worldmap [step] [radius]: samples the level you stand in as it generates (biomes, height, rings
 * and named regions, ungenerated land included) and writes a web map, one page that opens from disk, to
 * {@code <world>/exile_worldmap/<dimension>.html} beside its data ({@code .json}). The step defaults to 16 blocks; the
 * radius to the Boundary Seas' wrapping edge, or half the world border (at most 10,000) where there is no sea. The whole overworld disc takes a few minutes, off the server thread.
 */
public final class WorldMapCommand {
    private static final AtomicBoolean RUNNING = new AtomicBoolean();

    private WorldMapCommand() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("exile_wilderness").requires(s -> s.hasPermission(2))
                .then(Commands.literal("worldmap")
                        .executes(ctx -> export(ctx.getSource(), 16, 0))
                        .then(Commands.literal("probe").executes(ctx -> probe(ctx.getSource())))
                        .then(Commands.argument("step", IntegerArgumentType.integer(4, 128))
                                .executes(ctx -> export(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "step"), 0))
                                .then(Commands.argument("radius", IntegerArgumentType.integer(256, 30000))
                                        .executes(ctx -> export(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "step"),
                                                IntegerArgumentType.getInteger(ctx, "radius")))))));
    }

    private static int export(CommandSourceStack src, int step, int radiusArg) {
        if (!RUNNING.compareAndSet(false, true)) {
            src.sendFailure(Component.literal("A world map is already being made."));
            return 0;
        }
        ServerLevel level = src.getLevel();
        MinecraftServer server = level.getServer();
        RingBiomeSource rings = level.getChunkSource().getGenerator().getBiomeSource() instanceof RingBiomeSource r ? r : null;
        BoundarySea sea = rings == null ? BoundarySea.NONE : rings.sea();
        // The land's radius; with the Boundary Seas the map runs on to the square where the sea wraps.
        int border = sea.on() ? sea.radius() : (int) Math.min(10_000, level.getWorldBorder().getSize() / 2);
        int radius = radiusArg > 0 ? radiusArg : sea.on() ? sea.half() : border;
        WorldMapSampler.Source source = new WorldMapSampler.Source(level.getChunkSource().getGenerator(),
                level.getChunkSource().randomState(), LevelHeightAccessor.create(level.getMinBuildHeight(), level.getHeight()),
                level.getWorldBorder(), level.dimensionType().hasCeiling(), Places.of(level));
        WorldMapSampler sampler = new WorldMapSampler(source, step, radius);
        String dim = level.dimension().location().toString();
        String name = dim.replace(':', '_').replace('/', '_');
        Path dir = server.getWorldPath(LevelResource.ROOT).resolve("exile_worldmap");
        long seed = level.getSeed();
        // All but two cores: the map is an operator's tool run on a quiet server (pause pregeneration first).
        int threads = Math.max(2, Math.min(16, Runtime.getRuntime().availableProcessors() - 2));
        say(src, "Making the world map of " + dim + ": " + sampler.size() + " by " + sampler.size() + " samples, "
                + step + " blocks apart, on " + threads + " threads...");
        CompletableFuture.supplyAsync(() -> {
            try {
                WorldMapSampler.Result r = sampler.run(threads, line -> server.execute(() -> say(src, line)));
                return WorldMapPage.write(WorldMapPage.json(r, dim, seed, level.getSeaLevel(), border,
                        rings == null ? null : rings.layout(), sea), dir, name);
            } catch (Exception e) {
                throw new IllegalStateException(e);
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
