package com.cybersicilian.exile_wilderness.world.wayworks;

import java.util.concurrent.atomic.AtomicReferenceArray;

/** Change only the interior of a learned span. Native caves, ores and empty space outside it survive. */
final class WorldSpans {
    static final int LAND = 0, NETHER = 1, END = 2;
    private record Interval(int x, int z, int low, int high) {}
    private final AtomicReferenceArray<Interval> columns = new AtomicReferenceArray<>(4096);
    private final RealmTerrain realm;
    private final Karst karst;
    private final Relief relief;
    final int layer, shore;
    final long seed;

    WorldSpans(long seed, int layer, int shore) {
        this.seed = seed;
        this.layer = layer;
        this.shore = shore;
        relief = Relief.forSeed(seed);
        realm = layer == LAND ? null : new RealmTerrain(relief, layer == NETHER);
        karst = layer == LAND ? new Karst(relief, (x,z) -> 54 + relief.height(x,z)) : null;
    }

    private Interval sample(int x, int z) {
        double r2 = (double)x*x + (double)z*z;
        if (layer == LAND) {
            if (r2 > 704*704 && r2 < (double)(shore-192)*(shore-192) && shore > 896) {
                int h = karst.surface(x,z,54+relief.height(x,z));
                Karst.Span s = karst.sample(x,z,h);
                if (s != null) return new Interval(x,z,s.floor()+1,s.roof()-1);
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
        if (y < -56 || y > 160 || (layer == END ? original > 0 : original < 0)) return original;
        int slot = (x & 63) | ((z & 63) << 6);
        Interval c = columns.get(slot);
        if (c == null || x != c.x || z != c.z) {
            c = sample(x,z);
            columns.set(slot,c);
        }
        if (y < c.low || y > c.high) return original;
        return layer == END ? .16 : -.16;
    }
}
