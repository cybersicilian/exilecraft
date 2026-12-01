package com.cybersicilian.exile_wilderness.geo;

import java.util.Arrays;

/**
 * A named stream, river or lake. Two sources: the drainage plan's courses and lakes (geo/drainage/Watercourses), and
 * runs of river-biome (or still-water) columns traced on a sample grid. A traced body's id is the smallest sample key
 * in its run, so wherever the trace starts the river gets the same id, and so the same name; a planned body's comes
 * from its plan cell. samples are sorted packed keys on a grid of step blocks; closed is false when a trace hit its cap
 * (a very long river system), where the id can depend on where it started. length is its run in blocks, roughly.
 */
public record WaterBody(Kind kind, long id, String voice, String stem, String name, int step, long[] samples,
                        boolean closed, int x, int z, int length) {
    public enum Kind {
        RIVER("river", "River"), LAKE("lake", "Lake"),
        /** Open water past the lake cap: traced so it isn't traced again, never named. */
        SEA("sea", "Sea"),
        /** A planned course too small to be a river (last, so the others' names keep their hashes). */
        STREAM("stream", "Stream");

        public final String id;
        public final String label;

        Kind(String id, String label) {
            this.id = id;
            this.label = label;
        }
    }

    /** Whether the grid sample nearest (x, z) is part of this body. */
    public boolean contains(int bx, int bz) {
        return Arrays.binarySearch(samples, Seeded.pack(Math.floorDiv(bx + step / 2, step), Math.floorDiv(bz + step / 2, step))) >= 0;
    }

    /** Whether it runs (a stream or river), rather than standing. */
    public boolean runs() {
        return kind == Kind.RIVER || kind == Kind.STREAM;
    }

    /** How far (x, z) is from its nearest sample, in blocks. */
    public double distance(int bx, int bz) {
        double best = Double.MAX_VALUE;
        for (long key : samples) {
            best = Math.min(best, Math.hypot(Seeded.unpackX(key) * (double) step - bx, Seeded.unpackZ(key) * (double) step - bz));
        }
        return best;
    }

    public String title() {
        return Voice.capitalise(name);
    }
}
