package com.cybersicilian.exile_wilderness.geo;

import java.util.Arrays;

/**
 * A named river or lake: one connected run of river (or still-water) columns, traced on a sample grid. Its id is the
 * smallest sample key in the run, so wherever the trace starts the river gets the same id, and so the same name.
 * samples are the sorted packed grid keys; closed is false when the trace hit its cap (a very long river system),
 * where the id can depend on where it started.
 */
public record WaterBody(Kind kind, long id, String voice, String stem, String name, int step, long[] samples,
                        boolean closed, int x, int z) {
    public enum Kind {
        RIVER("river", "River"), LAKE("lake", "Lake"),
        /** Open water past the lake cap: traced so it isn't traced again, never named. */
        SEA("sea", "Sea");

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

    /** Length in blocks along its course, roughly: samples times the step, over the band's usual width of two. */
    public int length() {
        return samples.length * step / 2;
    }

    public String title() {
        return Voice.capitalise(name);
    }
}
