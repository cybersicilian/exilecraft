package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.Landmass;
import com.cybersicilian.exile_wilderness.geo.Region;
import com.cybersicilian.exile_wilderness.geo.WaterBody;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * /exile_wilderness places [radius]: the named geography round you (regions with their kind, ring and peak; rivers
 * and lakes; what the village here would be called), worked out off the server thread and also written to the log.
 * Radius 1,500 by default.
 */
public final class PlaceCommands {
    private PlaceCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("exile_wilderness").requires(s -> s.hasPermission(2))
                .then(Commands.literal("places")
                        .executes(ctx -> list(ctx.getSource(), 1500))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(100, 6000))
                                .executes(ctx -> list(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "radius"))))));
    }

    /** On a server's start, the places round spawn go to the log (off the server thread), so a fresh world shows them. */
    public static void onServerStarted(ServerStartedEvent event) {
        ServerLevel level = event.getServer().overworld();
        Geography g = Places.of(level);
        if (g == null) {
            return;
        }
        BlockPos spawn = level.getSharedSpawnPos();
        CompletableFuture.supplyAsync(() -> lines(g, spawn, 1000), Places.work()).whenComplete((lines, error) -> {
            if (error != null) {
                ExileWilderness.LOGGER.error("Places: couldn't name the land round spawn", error);
                return;
            }
            ExileWilderness.LOGGER.info("Places round spawn {}:", spawn.toShortString());
            lines.forEach(l -> ExileWilderness.LOGGER.info("Places: {}", l));
        });
    }

    private static int list(CommandSourceStack src, int radius) {
        ServerLevel level = src.getLevel();
        Geography g = Places.of(level);
        if (g == null) {
            src.sendFailure(Component.literal("This level has no named geography (only the ring-laid overworld does)." + dimensionLevels(level)));
            return 0;
        }
        BlockPos at = BlockPos.containing(src.getPosition());
        src.sendSuccess(() -> Component.literal("Working out the places within " + radius + " blocks..."), false);
        CompletableFuture.supplyAsync(() -> lines(g, at, radius), Places.work())
                .whenComplete((lines, error) -> level.getServer().execute(() -> {
                    if (error != null) {
                        ExileWilderness.LOGGER.error("Places: couldn't list the geography", error);
                        src.sendFailure(Component.literal("Couldn't work out the places: " + error));
                        return;
                    }
                    for (String line : lines) {
                        ExileWilderness.LOGGER.info("Places: {}", line);
                        src.sendSuccess(() -> Component.literal(line), false);
                    }
                }));
        return 1;
    }

    /** A dimension's recommended levels, its mob band from exile/mob_levels (places.json, by act; #1825), or "". */
    private static String dimensionLevels(ServerLevel level) {
        String id = level.dimension().location().toString();
        return com.cybersicilian.exile_core.event.MobLevelTable.INSTANCE.bands().stream()
                .filter(b -> b.scope() == com.cybersicilian.exile.rules.LevelBands.Scope.DIMENSION && b.key().equals(id))
                .findFirst().map(b -> " Its foes are levels " + b.min() + " to " + b.max() + ".").orElse("");
    }

    static List<String> lines(Geography g, BlockPos at, int radius) {
        List<String> out = new ArrayList<>();
        Region here = g.regionAt(at.getX(), at.getZ());
        WaterBody water = g.waterAt(at.getX(), at.getZ());
        Landmass land = g.landAt(at.getX(), at.getZ());
        out.add("Here: " + here.title() + (land == null ? "" : ", on " + land.name()) + (water == null ? "" : ", on " + water.name())
                + "; a village here would be " + String.join(" or ", g.settlementNames(at.getX(), at.getZ()).stream().limit(3).toList()));
        long t0 = System.nanoTime();
        List<Region> regions = g.regionsWithin(at.getX(), at.getZ(), radius);
        out.add(regions.size() + " regions:");
        for (Region r : regions) {
            String ring = g.regions().cells().ringName(r.key().ring());
            var band = Places.levels(ring);
            out.add("  " + r.title() + " (" + r.kind().id + ", " + ring + ", " + r.voice() + (band == null ? "" : ", " + band.text()) + ") at [" + r.x() + ", " + r.z() + "]"
                    + (r.peak() == null ? "" : "; " + r.peak().name() + " " + r.peak().y() + " at [" + r.peak().x() + ", " + r.peak().z() + "]"));
        }
        long t1 = System.nanoTime();
        List<WaterBody> waters = g.waterWithin(at.getX(), at.getZ(), radius);
        long t2 = System.nanoTime();
        out.add(waters.size() + " rivers and lakes:");
        for (WaterBody w : waters) {
            out.add("  " + w.title() + " (" + w.kind().id + ", about " + w.length() + " blocks" + (w.closed() ? "" : ", runs on past the trace")
                    + ") near [" + w.x() + ", " + w.z() + "]");
        }
        int longest = waters.stream().mapToInt(w -> w.samples().length).max().orElse(0);
        List<Landmass> lands = g.landWithin(at.getX(), at.getZ(), radius);
        long t3 = System.nanoTime();
        out.add(lands.size() + " islands and lands:");
        for (Landmass l : lands) {
            out.add("  " + l.title() + " (" + l.size().form() + ", " + String.format(java.util.Locale.ROOT, "%.2f", l.km2())
                    + " km2, " + l.voice() + (l.closed() ? "" : ", runs on past the trace") + ") at [" + l.x() + ", " + l.z() + "]");
        }
        out.add("Worked out in " + (t1 - t0) / 1_000_000 + " ms for the regions, " + (t2 - t1) / 1_000_000
                + " ms for the water and " + (t3 - t2) / 1_000_000 + " ms for the land; the biggest trace took " + longest + " samples");
        return out;
    }
}
