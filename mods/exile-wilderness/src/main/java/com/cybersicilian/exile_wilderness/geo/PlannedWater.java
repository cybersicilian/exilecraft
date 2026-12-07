package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.drainage.Watercourses;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * The drainage plan's streams, rivers and lakes as named bodies, for the place index. Named the way traced bodies are:
 * a voice from the ring at the body's anchor (a course's end, a lake's first cell), a stem, and the voice's form for
 * its kind ("stream", "river" or "lake"; a voice without one borrows the fallback's). Each body is made on first ask
 * and kept while the plan stands; with no plan (drainage off, or still being worked out) there are none.
 */
final class PlannedWater {
    /** Sets a planned body's id apart from a traced one's, a packed sample key far below this. */
    private static final long PLANNED = 0x4000_0000L << 32;
    private static final long LAKE = 1L << 31;
    /** How near a column must be to a stream's water to count as at it, so a quick crossing isn't missed. */
    private static final int MARGIN = 3;

    private final long seed;
    private final Cells cells;
    private final Voices voices;
    private final NameBook names;
    private final Supplier<Watercourses> source;
    private final Map<Long, WaterBody> made = new ConcurrentHashMap<>();
    private volatile Watercourses current;

    PlannedWater(long seed, Cells cells, Voices voices, Supplier<Watercourses> source, NameBook names) {
        this.seed = seed;
        this.cells = cells;
        this.voices = voices;
        this.names = names;
        this.source = source;
    }

    private Watercourses courses() {
        Watercourses w = source.get();
        if (w != current) {
            synchronized (this) {
                if (w != current) {
                    made.clear();
                    current = w;
                }
            }
        }
        return w;
    }

    /** The plan as it stands, or null while there is none. */
    Watercourses current() {
        return courses();
    }

    /** A body of a plan, named: kept while that plan stands, made afresh for any other. */
    WaterBody named(Watercourses w, Watercourses.Ref r) {
        if (courses() == w) {
            return body(w, r);
        }
        return make(w, r, id(r));
    }

    /** The planned body whose water is at (x, z), or null. */
    WaterBody at(int x, int z) {
        Watercourses w = courses();
        Watercourses.Ref r = w == null ? null : w.at(x, z, MARGIN);
        return r == null ? null : body(w, r);
    }

    /** Whether the plan has water at (x, z), without naming it (at() claims the body's name). */
    boolean has(int x, int z) {
        Watercourses w = courses();
        return w != null && w.at(x, z, MARGIN) != null;
    }

    /** The nearest planned body of a kind within radius, or null. */
    WaterBody near(int x, int z, WaterBody.Kind kind, int radius) {
        Watercourses w = courses();
        Watercourses.Ref r = w == null || kind == WaterBody.Kind.SEA ? null : w.nearest(x, z, kind, radius);
        return r == null ? null : body(w, r);
    }

    /** Every planned body with water within radius of (cx, cz). */
    List<WaterBody> within(int cx, int cz, int radius) {
        Watercourses w = courses();
        List<WaterBody> out = new ArrayList<>();
        if (w != null) {
            for (Watercourses.Ref r : w.within(cx, cz, radius)) {
                WaterBody b = body(w, r);
                if (b.distance(cx, cz) <= radius) {
                    out.add(b);
                }
            }
        }
        return out;
    }

    private WaterBody body(Watercourses w, Watercourses.Ref r) {
        return made.computeIfAbsent(id(r), k -> make(w, r, k));
    }

    private static long id(Watercourses.Ref r) {
        return PLANNED | (r.kind() == WaterBody.Kind.LAKE ? LAKE : 0) | r.id();
    }

    private WaterBody make(Watercourses w, Watercourses.Ref r, long id) {
        Watercourses.Shape s = w.shape(r);
        WaterBody.Kind kind = r.kind();
        long h = Seeded.hash(seed, s.anchorX(), s.anchorZ(), 0x3A7E + kind.ordinal());
        Voice voice = voices.forRing(cells.ringName(cells.ringOf(cells.cellAt(s.anchorX(), s.anchorZ()))), h);
        NameBook.Named named = names.claim("water:" + id + ":" + kind.id, voices.draws(voice, kind.id, h));
        String stem = named.stem();
        String name = named.name();
        int step = Watercourses.STEP;
        long[] keys = IntStream.range(0, s.xs().length)
                .mapToLong(k -> Seeded.pack(Math.floorDiv(s.xs()[k] + step / 2, step), Math.floorDiv(s.zs()[k] + step / 2, step)))
                .distinct().sorted().toArray();
        return new WaterBody(kind, id, voice.id(), stem, name, step, keys, true, s.midX(), s.midZ(), s.length());
    }
}
