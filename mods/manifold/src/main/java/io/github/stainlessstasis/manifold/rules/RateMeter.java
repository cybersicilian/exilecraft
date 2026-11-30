package io.github.stainlessstasis.manifold.rules;

/**
 * A moving mean of something counted as it happens, over the last {@code windowTicks} (a minute by default), kept in
 * one-second buckets (#1144). Nothing polls: {@link #add} is called when an amount crosses an edge, and {@link #perTick}
 * divides what the window holds by the ticks it covers. A meter that has watched for less than a window uses what it
 * saw. No Minecraft types, so JUnit tests it.
 */
public final class RateMeter {
    public static final int WINDOW_TICKS = 1200;
    public static final int BUCKET_TICKS = 20;

    private final int bucketTicks;
    private final double[] buckets;
    private long startTick;
    private long currentBucket;

    public RateMeter(long startTick) {
        this(startTick, WINDOW_TICKS, BUCKET_TICKS);
    }

    public RateMeter(long startTick, int windowTicks, int bucketTicks) {
        if (bucketTicks < 1 || windowTicks < bucketTicks) throw new IllegalArgumentException("window shorter than a bucket");
        this.bucketTicks = bucketTicks;
        this.buckets = new double[windowTicks / bucketTicks];
        restart(startTick);
    }

    /** Forgets everything and starts watching at {@code now}. */
    public void restart(long now) {
        java.util.Arrays.fill(buckets, 0);
        startTick = now;
        currentBucket = Math.floorDiv(now, bucketTicks);
    }

    /** Counts {@code amount} crossing at {@code now} (after the start). */
    public void add(long now, double amount) {
        advance(now);
        buckets[slot(currentBucket)] += amount;
    }

    /** The mean per tick over the window ending at {@code now}, or over the whole watch if it is shorter. */
    public double perTick(long now) {
        long span = observedTicks(now);
        if (span <= 0) return 0;
        advance(now);
        double sum = 0;
        for (double bucket : buckets) sum += bucket;
        return sum / span;
    }

    /** Ticks the mean covers at {@code now}: the ticks since the start, at most the window. */
    public long observedTicks(long now) {
        long windowCovers = (long) (buckets.length - 1) * bucketTicks + (now - currentBucketStart(now)) + 1;
        return Math.max(0, Math.min(now - startTick, windowCovers));
    }

    private long currentBucketStart(long now) {
        return Math.floorDiv(now, bucketTicks) * bucketTicks;
    }

    /** Clears the buckets that fell out of the window since the last call. */
    private void advance(long now) {
        long bucket = Math.floorDiv(now, bucketTicks);
        if (bucket <= currentBucket) return;
        long gone = Math.min(bucket - currentBucket, buckets.length);
        for (long i = 1; i <= gone; i++) buckets[slot(currentBucket + i)] = 0;
        currentBucket = bucket;
    }

    private int slot(long bucket) {
        return (int) Math.floorMod(bucket, (long) buckets.length);
    }
}
