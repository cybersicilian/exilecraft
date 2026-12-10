package com.cybersicilian.exile_wilderness.geo.drainage;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A stream tunnels under deep ground; a river never does, it cuts its valley open (#3192). */
class TunnelsTest {
    private static final DrainageConfig C = DrainageConfig.DEFAULT;

    @Test
    void aStreamTunnelsOnlyUnderMoreThanTheCover() {
        double stream = C.riverArea() / 4;
        assertFalse(C.tunnels(stream, C.tunnelCover()));
        assertTrue(C.tunnels(stream, C.tunnelCover() + 1));
    }

    @Test
    void aRiverIsOpenToTheSkyHoweverDeep() {
        assertFalse(C.tunnels(C.riverArea(), C.tunnelCover() + 1));
        assertFalse(C.tunnels(C.riverArea() * 10, 200));
    }

    @Test
    void waterTooLittleToBeAStreamStillTunnels() {
        DrainageConfig d = C;
        DrainageConfig noStreams = new DrainageConfig(true, d.cell(), 1e9, d.dryFloor(), d.lakeDepth(), d.lakeCells(),
                d.lakeMaxDepth(), d.lakeMaxCells(), d.minHalf(), d.widthScale(), d.widthArea(), d.maxHalf(),
                d.tunnelCover(), d.headroom(), d.jitter(), d.bow(), d.current(), d.riverArea());
        assertTrue(noStreams.tunnels(d.riverArea() * 10, d.tunnelCover() + 1));
    }
}
