package com.cybersicilian.exile_wilderness.world.rings;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class VoidEdgeTest {
    @Test
    void borderOf10000EndsOnChunkEdges() {
        assertFalse(VoidEdge.outside(10000, 624, 0), "chunk 624 holds blocks 9984 to 9999, inside");
        assertTrue(VoidEdge.outside(10000, 625, 0), "chunk 625 starts at 10000, outside");
        assertFalse(VoidEdge.outside(10000, -625, 0), "chunk -625 holds -10000 to -9985, inside");
        assertTrue(VoidEdge.outside(10000, -626, 0), "chunk -626 ends at -10001, outside");
    }

    @Test
    void eitherAxisOutsideIsVoid() {
        assertTrue(VoidEdge.outside(10000, 0, 625));
        assertTrue(VoidEdge.outside(10000, 0, -626));
        assertTrue(VoidEdge.outside(10000, 700, -700));
        assertFalse(VoidEdge.outside(10000, 624, -625), "the corner chunk is inside");
    }

    @Test
    void aChunkTheBorderCutsIsKept() {
        assertFalse(VoidEdge.outside(10008, 625, 0), "blocks 10000 to 10007 are inside a 10008 border");
        assertTrue(VoidEdge.outside(10008, 626, 0));
    }

    @Test
    void noRadiusMeansNoVoid() {
        assertFalse(VoidEdge.outside(0, 100000, 100000));
        assertFalse(VoidEdge.outside(-5, 100000, 0));
    }
}
