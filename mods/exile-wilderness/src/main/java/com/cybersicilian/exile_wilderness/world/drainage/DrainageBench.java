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
 * {@code /exile_wilderness drainage bench [cells]} (op 2): the plan's terrain read, plain against column-cached
 * ({@link LandSurface#forThread}), on the same cells of the running overworld, one thread each: time a cell, how often
 * they differ (they do where a {@code flat_cache} hides a y, which the cached read takes as chunk fill does), and how
 * far each strays from the real ground ({@code baseHeight}), which is what says whether the cached read is the better
 * one. Reports to the caller and the log ({@code [bench]}).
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
        src.sendSuccess(() -> Component.literal("Drainage bench: reading " + cells + " cells twice, plain then cached..."), false);
        return cells;
    }

    private static String bench(LandSurface plain, int radius, int cells) {
        int[] xs = new int[cells];
        int[] zs = new int[cells];
        Random random = new Random(1637);
        for (int i = 0; i < cells; i++) {
            double r = radius * Math.sqrt(random.nextDouble());
            double a = random.nextDouble() * Math.PI * 2;
            xs[i] = Math.floorDiv((int) (r * Math.cos(a)), CELL) * CELL + CELL / 2;
            zs[i] = Math.floorDiv((int) (r * Math.sin(a)), CELL) * CELL + CELL / 2;
        }
        LandSurface cached = plain.forThread();
        for (int i = 0; i < Math.min(WARM, cells); i++) {
            plain.surface(xs[i], zs[i]);
            cached.surface(xs[i], zs[i]);
        }
        // Interleaved in blocks, so the machine's load (other games, builds) falls on both alike.
        long plainNs = 0;
        long cachedNs = 0;
        int heightOff = 0;
        int heightFar = 0;
        int rainOff = 0;
        Stray plainStray = new Stray();
        Stray cachedStray = new Stray();
        for (int from = 0; from < cells; from += BLOCK) {
            int to = Math.min(cells, from + BLOCK);
            int[] heights = new int[to - from];
            float[] rain = new float[to - from];
            int[] cachedHeights = new int[to - from];
            long t0 = System.nanoTime();
            for (int i = from; i < to; i++) {
                heights[i - from] = plain.surface(xs[i], zs[i]);
                rain[i - from] = plain.rain(xs[i], zs[i]);
            }
            long t1 = System.nanoTime();
            for (int i = from; i < to; i++) {
                cachedHeights[i - from] = cached.surface(xs[i], zs[i]);
                if (cached.rain(xs[i], zs[i]) != rain[i - from]) {
                    rainOff++;
                }
            }
            long t2 = System.nanoTime();
            plainNs += t1 - t0;
            cachedNs += t2 - t1;
            for (int i = from; i < to; i++) {
                int off = Math.abs(cachedHeights[i - from] - heights[i - from]);
                heightOff += off > 0 ? 1 : 0;
                heightFar += off > 1 ? 1 : 0;
                if (i < TRUTH) {
                    int truth = plain.baseHeight(xs[i], zs[i]);
                    plainStray.add(heights[i - from] - truth);
                    cachedStray.add(cachedHeights[i - from] - truth);
                }
            }
        }
        double plainMs = plainNs / 1e6 / cells;
        double cachedMs = cachedNs / 1e6 / cells;
        return String.format("Drainage bench: %d cells; plain %.3f ms a cell, column-cached %.3f ms (%.1fx); "
                        + "%d heights differ (%d by more than a block) and %d rains differ; from the real ground over %d "
                        + "cells plain strays %s, cached %s.", cells, plainMs, cachedMs,
                plainMs / Math.max(1e-9, cachedMs), heightOff, heightFar, rainOff, plainStray.n, plainStray, cachedStray);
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
