package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.RegionClaims.Border;
import com.cybersicilian.exile_wilderness.geo.RegionClaims.Run;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.LongFunction;
import java.util.function.LongPredicate;

/**
 * Folds slivers into their neighbours, so no region is too small to hold a seat. The claimed layout (RegionClaims)
 * leaves strips of riverbank and folds of a ridge one or two cells across where claims meet; each such piece joins
 * the neighbour, in its own ring and outranking it (larger, or as large with a later slot), that it shares the
 * longest border with on its own side of water and steep rises, else the longest border at all. A neighbour that is
 * itself a sliver passes the piece on; rank only climbs, so every chain ends, at a region of full size or at a
 * cluster of slivers with nothing larger beside it (a lone islet). Pieces join only what they touch, so every region
 * stays in one piece, and each answer is a pure function of the claimed layout, never of who asks first.
 */
final class RegionSlivers {
    /**
     * The fewest cells a region keeps. Sites stand at least half a region apart (480 blocks), so the smallest region
     * spacing alone makes is about 480 blocks square, 2.25 ring cells of 320: a piece under 3 cells is ground the
     * terrain cut off where claims met, not a country of its own.
     */
    static final int MIN_CELLS = 3;

    /** A neighbour as a sliver sees it: its least touching cell, and its border, clean (same side) and in all. */
    private record Stretch(long cell, int clean, int total) {
        Stretch plus(Stretch o) {
            return new Stretch(Math.min(cell, o.cell), clean + o.clean, total + o.total);
        }
    }

    private record Pick(Region.Key key, Stretch stretch, int size) {
    }

    private static final Comparator<Pick> BEST = Comparator.<Pick>comparingInt(p -> -p.stretch().clean())
            .thenComparingInt(p -> -p.stretch().total())
            .thenComparingInt(p -> p.key().sx()).thenComparingInt(p -> p.key().sz());

    private final Cells cells;
    private final RegionClaims claims;
    private final RegionGrowth growth;
    private final LongFunction<Region.Key> claimed;
    private final LongPredicate full;

    /**
     * claimed: the key the claimed layout gives a cell, before slivers fold; full: a cheap test that a cell's
     * claimed piece already holds MIN_CELLS (true only when certain), sparing the flood that would prove it.
     */
    RegionSlivers(Cells cells, RegionClaims claims, RegionGrowth growth, LongFunction<Region.Key> claimed,
            LongPredicate full) {
        this.cells = cells;
        this.claims = claims;
        this.growth = growth;
        this.claimed = claimed;
        this.full = full;
    }

    /** The region a cell ends in once slivers have folded. */
    Region.Key resolve(long cell) {
        Region.Key key = claimed.apply(cell);
        long at = cell;
        while (!full.test(at)) {
            Run run = piece(at, key);
            int size = run.cells().size();
            if (size >= MIN_CELLS) {
                return key;
            }
            Map<Region.Key, Stretch> near = new LinkedHashMap<>();
            for (Map.Entry<Border, Integer> e : run.borders().entrySet()) {
                Region.Key n = claimed.apply(e.getKey().out());
                if (n.ring() == key.ring()) {
                    int clean = parted(e.getKey()) ? 0 : e.getValue();
                    near.merge(n, new Stretch(e.getKey().out(), clean, e.getValue()), Stretch::plus);
                }
            }
            Pick best = null;
            for (Map.Entry<Region.Key, Stretch> e : near.entrySet()) {
                long touch = e.getValue().cell();
                int n = full.test(touch) ? MIN_CELLS : piece(touch, e.getKey()).cells().size();
                Pick p = new Pick(e.getKey(), e.getValue(), n);
                if (outranks(p, key, size) && (best == null || BEST.compare(p, best) < 0)) {
                    best = p;
                }
            }
            if (best == null) {
                return key;
            }
            key = best.key();
            at = best.stretch().cell();
        }
        return key;
    }

    /** The claimed piece holding a cell, counted no further than MIN_CELLS. */
    private Run piece(long cell, Region.Key key) {
        return claims.flood(cell, c -> claimed.apply(c).equals(key), MIN_CELLS);
    }

    private static boolean outranks(Pick p, Region.Key key, int size) {
        if (p.size() != size) {
            return p.size() > size;
        }
        return p.key().sx() != key.sx() ? p.key().sx() > key.sx() : p.key().sz() > key.sz();
    }

    private boolean parted(Border b) {
        double[] a = cells.centre(b.in());
        double[] o = cells.centre(b.out());
        return growth.parted(a[0], a[1], o[0], o[1]);
    }
}
