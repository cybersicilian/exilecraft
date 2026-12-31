package com.cybersicilian.exile_command.role.work;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BlockedStopsTest {
    @Test void oneFailedApproachDoesNotCloseTheNeighbouringYardOrOtherWorkers() {
        var stops = new BlockedStops();
        var other = new BlockedStops();
        var at = new BlockPos(80, 68, -543);
        assertFalse(stops.any(100));
        stops.fail(at, 100);
        assertFalse(stops.skip(at, 99));
        assertFalse(stops.skip(at.above(), 100));
        assertFalse(stops.skip(at.north(), 100));
        assertFalse(other.skip(at, 100));
        assertTrue(stops.any(101));
        assertTrue(stops.skip(at, 100 + BlockedStops.RETRY - 1));
        assertFalse(stops.skip(at, 100 + BlockedStops.RETRY));
        assertFalse(stops.any(100 + BlockedStops.RETRY));
    }

    @Test void theBoundEvictsOnlyTheOldestStopAndRefreshesRepeatedFailures() {
        var stops = new BlockedStops();
        for (int i = 0; i < 128; i++) stops.fail(new BlockPos(i, 2, -4), 20);
        var renewed = new BlockPos(0, 2, -4);
        stops.fail(renewed, 22);
        stops.fail(new BlockPos(128, 2, -4), 23);
        assertTrue(stops.skip(renewed, 23));
        assertFalse(stops.skip(new BlockPos(1, 2, -4), 23));
        assertTrue(stops.skip(new BlockPos(2, 2, -4), 23));
        assertTrue(stops.skip(renewed, 20 + BlockedStops.RETRY));
        stops.fail(new BlockPos(-32, 2, 6), 5);
        assertFalse(stops.skip(renewed, 23));
    }
}
