package com.cybersicilian.exile_wilderness.city;

/**
 * The ground a city is planned on, in its local frame: the first free block above the ground and whether water
 * stands over it. The world adapter reads it from the chunk generator's noise before any chunk exists; tests and the
 * dump use {@link #FLAT}.
 */
public interface Terrain {
    int y(int x, int z);

    boolean wet(int x, int z);

    Terrain FLAT = new Terrain() {
        public int y(int x, int z) {
            return 0;
        }

        public boolean wet(int x, int z) {
            return false;
        }
    };

    /** The highest minus the lowest ground among a rect's corners and centre; wet anywhere there counts as no site. */
    static int relief(Terrain t, Rect r) {
        int[][] pts = {{r.x0(), r.z0()}, {r.x1(), r.z0()}, {r.x0(), r.z1()}, {r.x1(), r.z1()}, {r.cx(), r.cz()}};
        int lo = Integer.MAX_VALUE;
        int hi = Integer.MIN_VALUE;
        for (int[] p : pts) {
            if (t.wet(p[0], p[1])) {
                return Integer.MAX_VALUE;
            }
            int y = t.y(p[0], p[1]);
            lo = Math.min(lo, y);
            hi = Math.max(hi, y);
        }
        return hi - lo;
    }

    /** A rect's floor: the rounded mean of its corners and centre. */
    static int floor(Terrain t, Rect r) {
        int[][] pts = {{r.x0(), r.z0()}, {r.x1(), r.z0()}, {r.x0(), r.z1()}, {r.x1(), r.z1()}, {r.cx(), r.cz()}, {r.cx(), r.cz()}};
        int sum = 0;
        for (int[] p : pts) {
            sum += t.y(p[0], p[1]);
        }
        return Math.round(sum / (float) pts.length);
    }
}
