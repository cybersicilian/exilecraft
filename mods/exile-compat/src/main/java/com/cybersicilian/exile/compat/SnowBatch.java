package com.cybersicilian.exile.compat;

/**
 * How Snow Under Trees' walks are batched ({@code snowundertrees.SnowBatchMixin}, {@code SnowMeltBatchMixin}). It
 * lives outside the mixin package because a mixin class may hold no non-private static field: Mixin rejects the
 * whole mixin, mod construction fails, and every mod after it loses its registry events (5 Dec crash, #2283).
 */
public final class SnowBatch {
    /** Ticks between walks: 48 divides by it, so the odds stay whole. */
    public static final int EVERY = 8;

    private SnowBatch() {
    }
}
