package com.cybersicilian.exile_wilderness.world.wayworks.far;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * {@code /exile_wilderness far check [radius]} (#3451): how far the seed's far terrain ({@link FarTerrain}) strays from
 * the real ground in the loaded chunks around the caller, so the far view's fit is measured rather than eyeballed. Each
 * loaded chunk within {@code radius} chunks gives 16 columns (every fourth block, at their middles); the real top is
 * the chunk's MOTION_BLOCKING_NO_LEAVES height (ground or water), the far one the higher of ground and water. Reports
 * how many columns were compared, the mean and median miss, the share within 2 blocks, and the worst column. A tree
 * trunk or a structure counts as a miss, so the median is the figure to judge by. Works whatever the far source is.
 */
public final class FarCheck {
    /** Far columns per chunk side: every fourth block. */
    private static final int STEP = 4;
    private static final int WIDTH = 16 / STEP;
    private static final int GOOD = 2;

    private FarCheck() {
    }

    public static void register(net.neoforged.neoforge.event.RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("exile_wilderness").requires(s -> s.hasPermission(2))
                .then(Commands.literal("far").then(Commands.literal("check").executes(ctx -> check(ctx, 4))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, 16))
                                .executes(ctx -> check(ctx, IntegerArgumentType.getInteger(ctx, "radius")))))));
    }

    /** One loaded chunk's real tops at the far columns' middles, row by row. */
    private record Real(int x0, int z0, int[] tops) {
    }

    private static int check(CommandContext<CommandSourceStack> ctx, int radius) {
        CommandSourceStack src = ctx.getSource();
        ServerLevel level = src.getLevel();
        BlockPos at = BlockPos.containing(src.getPosition());
        // The real heights are read here, on the server thread; the far ones off it (the first may wait on the plan).
        List<Real> real = new ArrayList<>();
        for (int cz = (at.getZ() >> 4) - radius; cz <= (at.getZ() >> 4) + radius; cz++) {
            for (int cx = (at.getX() >> 4) - radius; cx <= (at.getX() >> 4) + radius; cx++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                int[] tops = new int[WIDTH * WIDTH];
                for (int j = 0; j < WIDTH; j++) {
                    for (int i = 0; i < WIDTH; i++) {
                        tops[j * WIDTH + i] = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                i * STEP + STEP / 2, j * STEP + STEP / 2);
                    }
                }
                real.add(new Real(cx << 4, cz << 4, tops));
            }
        }
        if (real.isEmpty()) {
            src.sendFailure(Component.literal("No loaded chunks around you to compare."));
            return 0;
        }
        src.sendSuccess(() -> Component.literal("Comparing far terrain with " + real.size() + " loaded chunks..."), false);
        FarTerrain far = new FarTerrain(level);
        CompletableFuture.supplyAsync(() -> compare(far, real))
                .whenComplete((text, err) -> level.getServer().execute(() -> {
                    if (err != null) {
                        src.sendFailure(Component.literal("Far check failed: " + err));
                    } else {
                        src.sendSuccess(() -> Component.literal(text), false);
                    }
                }));
        return real.size();
    }

    private static String compare(FarTerrain far, List<Real> real) {
        int[] misses = new int[real.size() * WIDTH * WIDTH];
        int n = 0;
        int good = 0;
        long sum = 0;
        int worst = -1;
        int worstX = 0;
        int worstZ = 0;
        for (Real r : real) {
            FarColumn[] cols = far.section(r.x0(), r.z0(), STEP, WIDTH);
            for (int k = 0; k < cols.length; k++) {
                FarColumn c = cols[k];
                int farTop = Math.max(c.groundTop(), c.fluidTop()) - 1;
                int miss = Math.abs(farTop - r.tops()[k]);
                misses[n++] = miss;
                sum += miss;
                good += miss <= GOOD ? 1 : 0;
                if (miss > worst) {
                    worst = miss;
                    worstX = r.x0() + (k % WIDTH) * STEP + STEP / 2;
                    worstZ = r.z0() + (k / WIDTH) * STEP + STEP / 2;
                }
            }
        }
        java.util.Arrays.sort(misses, 0, n);
        return String.format("Far terrain vs real: %d columns, mean miss %.1f, median %d, %d%% within %d blocks; worst %d at %d %d",
                n, sum / (double) n, misses[n / 2], 100 * good / n, GOOD, worst, worstX, worstZ);
    }
}
