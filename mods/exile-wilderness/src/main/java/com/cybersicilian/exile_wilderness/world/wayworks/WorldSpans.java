package com.cybersicilian.exile_wilderness.world.wayworks;

import java.util.concurrent.atomic.AtomicReferenceArray;
import org.jetbrains.annotations.Nullable;

/** Change only the interior of a learned span. Native caves, ores and empty space outside it survive. */
final class WorldSpans {
    static final int LAND = 0, NETHER = 1, END = 2;
    private static final int SEA = 63;
    /** One opening, and on land a second below it. */
    private record Interval(int x, int z, int low, int high, int low2, int high2) {
        Interval(int x, int z, int low, int high) { this(x,z,low,high,1,0); }
        static Interval of(int x, int z, Karst.Span a, Karst.Span b) {
            return b == null ? new Interval(x,z,a.floor()+1,a.roof()-1)
                    : new Interval(x,z,a.floor()+1,a.roof()-1,b.floor()+1,b.roof()-1);
        }
        boolean holds(int y) { return y >= low && y <= high || y >= low2 && y <= high2; }
    }
    private final AtomicReferenceArray<Interval> columns = new AtomicReferenceArray<>(4096);
    private final RealmTerrain realm;
    private final WayworksOffset land;
    final int layer, shore;
    final long seed;

    /** {@code land} is the overworld's relief, whose ground the cuts follow; without it the land gets none. */
    WorldSpans(long seed, int layer, int shore, @Nullable WayworksOffset land) {
        this.seed = seed;
        this.layer = layer;
        this.shore = shore;
        this.land = land;
        realm = layer == LAND ? null : new RealmTerrain(Relief.forSeed(seed), layer == NETHER);
    }

    private Interval sample(int x, int z) {
        double r2 = (double)x*x + (double)z*z;
        if (layer == LAND) {
            if (land != null && r2 > 704*704 && r2 < (double)(shore-192)*(shore-192) && shore > 896) {
                Karst karst = land.terrain().karst();
                Karst.Span s = karst.sample(x,z,land), under = karst.under(x,z,land);
                if (s != null && s.roof() >= SEA && land.graded(x,z)) s = under;
                if (s != null) return Interval.of(x,z,s,under);
            }
        } else if (layer == NETHER) {
            // Leave the coreward seam, starting area and upper Nether intact.
            if (r2 > 128*128) {
                var c = realm.column(x,z,0);
                return new Interval(x,z,Math.max(25,c.floor()+1),c.ceiling()-1);
            }
        } else if (r2 > 1088*1088) {
            var c = realm.column(x,z,0);
            if (!c.empty()) return new Interval(x,z,c.bottom(),c.floor());
        }
        return new Interval(x,z,1,0);
    }

    double apply(int x, int y, int z, double original) {
        if (y < -56 || y > (layer == LAND ? 236 : 160) || (layer == END ? original > 0 : original < 0)) return original;
        int slot = (x & 63) | ((z & 63) << 6);
        Interval c = columns.get(slot);
        if (c == null || x != c.x || z != c.z) {
            c = sample(x,z);
            columns.set(slot,c);
        }
        if (!c.holds(y)) return original;
        return layer == END ? .16 : -.16;
    }
}
