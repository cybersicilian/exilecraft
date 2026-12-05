package com.cybersicilian.exile_core.sky;

import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Where on the server the game is looking while it ticks something: an entity, a player, a block entity, a bed
 * (docs/sky.md § The local sun). While a place is set, its level's {@code isDay}, {@code getSkyDarken} and
 * {@code getTimeOfDay} answer for that place's sun ({@link LocalSky}); with none set they keep the world clock's.
 *
 * <p>A stack, because ticks nest (a passenger inside its vehicle's tick), kept in plain arrays so the hot paths
 * allocate nothing. Each thread has its own: Async (#896) ticks entities on several threads at once, and a shared stack
 * lost its depth between them.
 */
public final class SkyContext {
    private static final ThreadLocal<SkyContext> STACK = ThreadLocal.withInitial(SkyContext::new);

    private Level[] levels = new Level[8];
    private int[] xs = new int[8], zs = new int[8];
    private int depth;

    private SkyContext() {
    }

    /** Sets the place being ticked on this thread; every push is paired with a {@link #pop} in a {@code finally}. */
    public static void push(Level level, int blockX, int blockZ) {
        SkyContext s = STACK.get();
        if (s.depth == s.levels.length) {
            s.levels = java.util.Arrays.copyOf(s.levels, s.depth * 2);
            s.xs = java.util.Arrays.copyOf(s.xs, s.depth * 2);
            s.zs = java.util.Arrays.copyOf(s.zs, s.depth * 2);
        }
        s.levels[s.depth] = level;
        s.xs[s.depth] = blockX;
        s.zs[s.depth] = blockZ;
        s.depth++;
    }

    public static void pop() {
        SkyContext s = STACK.get();
        if (s.depth > 0) s.levels[--s.depth] = null;
    }

    /** Whether a place in this level is set on this thread. */
    static boolean in(Level level) {
        return current() == level;
    }

    /** The level whose place is set on this thread, or null. */
    static @Nullable Level current() {
        SkyContext s = STACK.get();
        return s.depth > 0 ? s.levels[s.depth - 1] : null;
    }

    static int x() {
        SkyContext s = STACK.get();
        return s.xs[s.depth - 1];
    }

    static int z() {
        SkyContext s = STACK.get();
        return s.zs[s.depth - 1];
    }
}
