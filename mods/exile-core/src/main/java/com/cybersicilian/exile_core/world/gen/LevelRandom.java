package com.cybersicilian.exile_core.world.gen;

import com.mojang.logging.LogUtils;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.BitRandomSource;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.SingleThreadedRandomSource;

/**
 * Preserve the server's stream even when a worker incorrectly asks the level for randomness (#3633).
 * A worker gets a private stream, including its Gaussian cache. This is only for the level's ambient
 * source. Seeded world generation must still use its own context, never this fallback.
 */
public final class LevelRandom implements BitRandomSource {
    private final Thread owner = Thread.currentThread();
    private final LegacyRandomSource original;
    private final AtomicBoolean reported = new AtomicBoolean();
    private final ThreadLocal<BitRandomSource> workers = ThreadLocal.withInitial(
            () -> new SingleThreadedRandomSource(RandomSupport.generateUniqueSeed()));

    public LevelRandom(LegacyRandomSource original) {
        this.original = original;
    }

    private BitRandomSource current() {
        if (Thread.currentThread() == owner) return original;
        if (reported.compareAndSet(false, true)) {
            LogUtils.getLogger().warn("Off-thread level random access on {} (#3633), using a private stream",
                    Thread.currentThread().getName(), new Throwable("First off-thread caller"));
        }
        return workers.get();
    }

    @Override public int next(int bits) { return current().next(bits); }
    @Override public void setSeed(long seed) { current().setSeed(seed); }
    @Override public double nextGaussian() { return current().nextGaussian(); }
    @Override public RandomSource fork() { return current().fork(); }
    @Override public PositionalRandomFactory forkPositional() { return current().forkPositional(); }
}
