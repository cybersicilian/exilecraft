package com.cybersicilian.exile_core.sky;

import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Where on the server the game is looking while it ticks something: an entity, a player, a block entity, a bed
 * (docs/sky.md § The local sun). While a place is set, its level's {@code isDay}, {@code getSkyDarken} and
 * {@code getTimeOfDay} answer for that place's sun ({@link LocalSky}); with none set they keep the world clock's.
 *
 * <p>A stack, because ticks nest (a passenger inside its vehicle's tick), kept in plain arrays so the hot paths
 * allocate nothing. Only the server thread sets places, and only that thread reads them.
 */
public final class SkyContext {
    private static Level[] levels = new Level[8];
    private static int[] xs = new int[8], zs = new int[8];
    private static int depth;
    private static @Nullable Thread owner;

    private SkyContext() {
    }

    /** Sets the place being ticked; every push is paired with a {@link #pop} in a {@code finally}. */
    public static void push(Level level, int blockX, int blockZ) {
        if (depth == 0) owner = Thread.currentThread();
        if (depth == levels.length) {
            levels = java.util.Arrays.copyOf(levels, depth * 2);
            xs = java.util.Arrays.copyOf(xs, depth * 2);
            zs = java.util.Arrays.copyOf(zs, depth * 2);
        }
        levels[depth] = level;
        xs[depth] = blockX;
        zs[depth] = blockZ;
        depth++;
    }

    public static void pop() {
        if (depth > 0) levels[--depth] = null;
    }

    /** Whether a place in this level is set on this thread. */
    static boolean in(Level level) {
        return depth > 0 && levels[depth - 1] == level && owner == Thread.currentThread();
    }

    /** The level whose place is set on this thread, or null. */
    static @Nullable Level current() {
        return depth > 0 && owner == Thread.currentThread() ? levels[depth - 1] : null;
    }

    static int x() {
        return xs[depth - 1];
    }

    static int z() {
        return zs[depth - 1];
    }
}
