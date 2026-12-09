package com.cybersicilian.exile_wilderness.world.drainage;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.rings.RingInstaller;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.Random;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /exile_wilderness drainage bench [cells]} (op 2): the plan's terrain read, the point density bisected to the
 * block ({@link LandSurface#pointSurface}, before #1619) against the noise cells' corners interpolated as chunk fill
 * does ({@link LandSurface#surface}), both column-cached ({@link LandSurface#forThread}), on the same cells of the
 * running overworld, one thread: time a cell, how often they differ, and how far each strays from the real ground
 * ({@code baseHeight}), which is what says which reading is the better one. Reports to the caller and the log
 * ({@code [bench]}).
 */
final class DrainageBench {
    private static final int WARM = 100;
    private static final int CELL = 32;
    private static final int BLOCK = 50;
    /** How many of the cells are compared with the real ground (dear: a noise chunk each). */
    private static final int TRUTH = 300;

    private DrainageBench() {
    }

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("exile_wilderness").requires(s -> s.hasPermission(2))
                .then(Commands.literal("drainage").then(Commands.literal("bench").executes(c -> run(c, 1500))
                        .then(Commands.argument("cells", IntegerArgumentType.integer(10, 100_000))
                                .executes(c -> run(c, IntegerArgumentType.getInteger(c, "cells")))))));
    }

    private static int run(CommandContext<CommandSourceStack> ctx, int cells) {
        CommandSourceStack src = ctx.getSource();
        ServerLevel level = src.getServer().overworld();
        int radius = RingInstaller.borderRadius();
        if (radius <= 0) {
            src.sendFailure(Component.literal("The overworld has no rings, so there is no plan to read for."));
            return 0;
        }
        LandSurface land = LandSurface.of(level.getChunkSource().getGenerator(), level.getChunkSource().randomState(), level);
        Thread t = new Thread(() -> {
            String report = bench(land, radius, cells);
            ExileWilderness.LOGGER.info("[bench] {}", report);
            src.getServer().execute(() -> src.sendSuccess(() -> Component.literal(report), false));
        }, "Exile Wilderness drainage bench");
        t.setDaemon(true);
        t.start();
        src.sendSuccess(() -> Component.literal("Drainage bench: reading " + cells + " cells twice, by points then by corners..."), false);
        return cells;
    }

    private static String bench(LandSurface land, int radius, int cells) {
        int[] xs = new int[cells];
        int[] zs = new int[cells];
        Random random = new Random(1637);
        for (int i = 0; i < cells; i++) {
            double r = radius * Math.sqrt(random.nextDouble());
            double a = random.nextDouble() * Math.PI * 2;
            xs[i] = Math.floorDiv((int) (r * Math.cos(a)), CELL) * CELL + CELL / 2;
            zs[i] = Math.floorDiv((int) (r * Math.sin(a)), CELL) * CELL + CELL / 2;
        }
        LandSurface read = land.forThread();
        for (int i = 0; i < Math.min(WARM, cells); i++) {
            read.pointSurface(xs[i], zs[i]);
            read.surface(xs[i], zs[i]);
        }
        // Interleaved in blocks, so the machine's load (other games, builds) falls on both alike.
        long pointNs = 0;
        long cornerNs = 0;
        int heightOff = 0;
        int heightFar = 0;
        Stray pointStray = new Stray();
        Stray cornerStray = new Stray();
        for (int from = 0; from < cells; from += BLOCK) {
            int to = Math.min(cells, from + BLOCK);
            int[] points = new int[to - from];
            int[] corners = new int[to - from];
            long t0 = System.nanoTime();
            for (int i = from; i < to; i++) {
                points[i - from] = read.pointSurface(xs[i], zs[i]);
            }
            long t1 = System.nanoTime();
            for (int i = from; i < to; i++) {
                corners[i - from] = read.surface(xs[i], zs[i]);
            }
            long t2 = System.nanoTime();
            pointNs += t1 - t0;
            cornerNs += t2 - t1;
            for (int i = from; i < to; i++) {
                int off = Math.abs(corners[i - from] - points[i - from]);
                heightOff += off > 0 ? 1 : 0;
                heightFar += off > 1 ? 1 : 0;
                if (i < TRUTH) {
                    int truth = land.baseHeight(xs[i], zs[i]);
                    pointStray.add(points[i - from] - truth);
                    cornerStray.add(corners[i - from] - truth);
                }
            }
        }
        double pointMs = pointNs / 1e6 / cells;
        double cornerMs = cornerNs / 1e6 / cells;
        return String.format("Drainage bench: %d cells; by points %.3f ms a cell, by corners %.3f ms (%.1fx); "
                        + "%d heights differ (%d by more than a block); from the real ground over %d cells by points "
                        + "strays %s, by corners %s.", cells, pointMs, cornerMs, pointMs / Math.max(1e-9, cornerMs),
                heightOff, heightFar, pointStray.n, pointStray, cornerStray);
    }

    /** How far a reading is from the real ground: mean absolute, mean signed and worst, in blocks. */
    private static final class Stray {
        private int n;
        private long abs;
        private long sum;
        private int worst;

        void add(int off) {
            n++;
            abs += Math.abs(off);
            sum += off;
            worst = Math.max(worst, Math.abs(off));
        }

        @Override
        public String toString() {
            return n == 0 ? "(none)" : String.format("%.2f blocks on average (%+.2f), %d at worst",
                    (double) abs / n, (double) sum / n, worst);
        }
    }
}
