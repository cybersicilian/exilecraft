package com.cybersicilian.exile.rules.wild;

import java.util.Locale;

/** A visit, never the location of a living animal. Positive Z is south. Times are local day ticks. */
public record GrazerTrack(long when, From from) {
    public static final long DAY = 24_000;
    public static final long LIFETIME = 2 * DAY;

    public enum From {
        NORTH, SOUTH, EAST, WEST, HERE;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        /** The animal's departure point relative to the lick, kept only as a rough bearing. */
        public static From offset(int x, int z) {
            if (x == 0 && z == 0) return HERE;
            if (Math.abs((long) x) > Math.abs((long) z)) return x > 0 ? EAST : WEST;
            return z > 0 ? SOUTH : NORTH;
        }
    }

    public enum Window {
        DAWN, DUSK, CLOSED;

        public static Window at(long time) {
            long tick = Math.floorMod(time, DAY);
            if (tick >= 22_500 || tick <= 1_000) return DAWN;
            if (tick >= 11_500 && tick <= 13_500) return DUSK;
            return CLOSED;
        }
    }

    public boolean readable(long now) {
        long age = now - when;
        return now >= when && age >= 0 && age < LIFETIME && Window.at(when) != Window.CLOSED;
    }
}
