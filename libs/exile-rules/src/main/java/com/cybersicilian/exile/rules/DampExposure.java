package com.cybersicilian.exile.rules;

/** Loaded minutes of room exposure, independent of wall time, room ownership and the number of observers. */
public final class DampExposure {
    public static final int INTERVAL = 1200;

    public enum Material {
        DIRT(3, 3), GRAVEL(5, 4), TIMBER(20, 21), ROT(10, 11),
        MASONRY(12, 13), COPPER(15, 16), IRON(20, 21), STRAW(8, 9), THATCH(15, 16),
        MUD(3, 3), SPONGE(10, 11), MOSS(12, 13);

        private final int first, spread;

        Material(int first, int spread) {
            this.first = first;
            this.spread = spread;
        }

        /** Stagger neighbouring blocks so a floor does not give way all at once. */
        public int minutes(long position) {
            long hash = position * 0x9e3779b97f4a7c15L;
            return first + Math.floorMod(Long.hashCode(hash ^ (hash >>> 23)), spread);
        }
    }

    private DampExposure() {}

    public static boolean active(boolean enclosed, RoomClimate.Reading air) {
        return enclosed && air.wetness() == RoomClimate.Wetness.DAMP;
    }

    /** Allow a full queue of 256 scans, but never count a missed minute or a clock rollback. */
    static boolean recent(long sample, long now) {
        long last = sample >>> 8;
        return sample != 0 && now >= last && now - last < INTERVAL + 300;
    }

    public static long consecutive(long previous, long now) {
        return sample(recent(previous, now) ? previous : 0, now);
    }

    /** Low byte holds minutes, upper bits the last sample tick. Two rooms may share one wall. */
    public static long sample(long previous, long tick) {
        return sample(previous, tick, 1);
    }

    public static long sample(long previous, long tick, int progress) {
        if (progress <= 0) return previous;
        long last = previous >>> 8;
        if (previous != 0 && tick >= last && tick - last < INTERVAL) return previous;
        return (tick << 8) | Math.min(255, minutes(previous) + Math.min(progress, 255));
    }

    public static int minutes(long sample) { return (int) (sample & 255); }
}
