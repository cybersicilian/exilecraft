package com.cybersicilian.exile_core.compat.create.tank;

/** Bounds of the rated store in blocks and millibuckets. Reserve integer space
 * for the largest allowed saved tower, not just today's formation limit. */
final class TankLimits {
    static final int MAX_WIDTH = 9;
    static final int MAX_HEIGHT = 64;
    static final int MAX_BUCKETS = Integer.MAX_VALUE / 1000 / MAX_WIDTH / MAX_WIDTH / MAX_HEIGHT;

    private TankLimits() {}

    static int perBlock(int buckets, int nativeBuckets, int multiple) {
        long requested = buckets > 0 ? buckets : (long) nativeBuckets * multiple;
        return Math.clamp(requested, 1, MAX_BUCKETS) * 1000;
    }

    static int capacity(int unit, long cells) {
        return (int) (Math.clamp(cells, 1L, Integer.MAX_VALUE / (long) unit) * unit);
    }
}
