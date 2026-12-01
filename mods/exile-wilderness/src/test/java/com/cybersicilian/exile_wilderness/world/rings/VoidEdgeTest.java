package com.cybersicilian.exile_wilderness.world.rings;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class VoidEdgeTest {
    @Test
    void onTheAxesTheEdgeFallsOnChunkEdges() {
        assertFalse(VoidEdge.outside(10000, 624, 0), "chunk 624 holds blocks 9984 to 9999, inside");
        assertFalse(VoidEdge.cut(10000, 624, 0), "and none of its columns is outside");
        assertTrue(VoidEdge.outside(10000, 625, 0), "chunk 625 starts at 10000, outside");
        assertFalse(VoidEdge.outside(10000, -625, 0), "chunk -625 holds -10000 to -9985, inside");
        assertTrue(VoidEdge.outside(10000, -626, 0), "chunk -626 ends at -10001, outside");
        assertTrue(VoidEdge.outside(10000, 0, 625));
        assertTrue(VoidEdge.outside(10000, 0, -626));
    }

    @Test
    void theSquaresCornersAreVoid() {
        assertTrue(VoidEdge.outside(10000, 624, -625), "the square's corner chunk is 14,000 out");
        assertTrue(VoidEdge.outside(10000, 450, 450), "7,200 on both axes is 10,183 out");
        assertFalse(VoidEdge.outside(10000, 440, 440), "7,040 on both axes is 9,957 out");
    }

    @Test
    void theEdgeCutsChunksOnTheDiagonal() {
        // Chunk 441 spans 7,056 to 7,071: its near corner is 9,979 out, its far corner 10,000.5 out.
        assertTrue(VoidEdge.cut(10000, 441, 441));
        assertFalse(VoidEdge.outside(10000, 441, 441));
        assertFalse(VoidEdge.columnOutside(10000, 7056, 7056));
        assertTrue(VoidEdge.columnOutside(10000, 7071, 7071));
        assertTrue(VoidEdge.cut(10000, -442, 441), "the same, mirrored");
    }

    @Test
    void columnsAreJudgedByTheirCentres() {
        assertFalse(VoidEdge.columnOutside(10000, 9999, 0));
        assertTrue(VoidEdge.columnOutside(10000, 10000, 0));
        assertFalse(VoidEdge.columnOutside(10000, -10000, -1));
        assertTrue(VoidEdge.columnOutside(10000, -10001, 0));
    }

    @Test
    void noRadiusMeansNoEdge() {
        assertFalse(VoidEdge.outside(0, 100000, 100000));
        assertFalse(VoidEdge.outside(-5, 100000, 0));
        assertFalse(VoidEdge.cut(0, 441, 441));
        assertFalse(VoidEdge.columnOutside(0, 100000, 0));
    }
}
