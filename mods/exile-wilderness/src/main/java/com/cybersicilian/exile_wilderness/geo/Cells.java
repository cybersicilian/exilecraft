package com.cybersicilian.exile_wilderness.geo;

/**
 * The map's cell layout as geography sees it: which cell owns a column, where a cell's centre is, and which ring
 * (band of distance from the centre) it belongs to. Exile Wilderness's RingLayout is one; tests use a plain grid.
 */
public interface Cells {
    /** The cell (an opaque packed key) that owns the column at (x, z). */
    long cellAt(int x, int z);

    /** The cell's centre in blocks: {x, z}. */
    double[] centre(long cell);

    /** The ring index of a cell, 0 innermost; ringCount() for cells past the last ring. */
    int ringOf(long cell);

    int ringCount();

    /** The ring's name ("wake", "settling"), or "beyond" past the last ring. */
    String ringName(int ring);

    /**
     * The radius of the sphere the map draws (docs/globe.md § Generated on the sphere): spacing, reach and amounts are
     * then measured on the ball. 0 for a flat map (test grids), measured on the map itself.
     */
    default double sphereRadius() {
        return 0;
    }

    /** True for a point in the Boundary Seas, past the land's circle; never on a map without them. */
    default boolean boundarySea(double x, double z) {
        return false;
    }

    /** Points across the Boundary Seas, mid-strait round the land, first due north (where its name is written). */
    default int[][] boundaryProbes() {
        return new int[0][];
    }

    /** True when the column at (x, z) lies in the named ring or farther out; an unknown name is never reached. */
    default boolean atOrBeyond(String ring, int x, int z) {
        int here = ringOf(cellAt(x, z));
        for (int k = 0; k <= here; k++) {
            if (ring.equals(ringName(k))) {
                return true;
            }
        }
        return false;
    }
}
