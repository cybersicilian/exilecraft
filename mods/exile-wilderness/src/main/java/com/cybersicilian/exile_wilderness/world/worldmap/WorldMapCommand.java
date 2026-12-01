package com.cybersicilian.exile_wilderness.world.worldmap;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.places.Places;
import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import com.cybersicilian.exile_wilderness.world.sea.BoundarySea;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelHeightAccessor;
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
        int threads = Math.max(2, Math.min(8, Runtime.getRuntime().availableProcessors() / 2));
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

    private static void say(CommandSourceStack src, String line) {
        ExileWilderness.LOGGER.info(line);
        src.sendSuccess(() -> Component.literal(line), false);
    }
}
