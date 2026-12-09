package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

/** A room bounded by the sky: a doorway with no door is an opening, not a leak into the world (2026-12-07). */
class RoomScanBoundTest {
    /** A 5 x 3 x 5 box with a doorless doorway, two high, in its east wall. */
    private static RoomTest.Box archedBox() {
        RoomTest.Box b = new RoomTest.Box(5, 3, 5);
        b.overrides.put(new Pos(6, 1, 3), BlockGrid.Kind.OPEN);
        b.overrides.put(new Pos(6, 2, 3), BlockGrid.Kind.OPEN);
        return b;
    }

    /** Under the box's roof: its footprint, walls included, below the roof. */
    private static final Predicate<Pos> ROOFED = c -> c.x() >= 0 && c.x() <= 6 && c.z() >= 0 && c.z() <= 6 && c.y() <= 4;

    @Test
    void anUnboundedFillLeaksOutTheDoorway() {
        assertFalse(RoomScan.scan(archedBox(), new Pos(3, 1, 3), RoomScan.DEFAULT_MAX_VOLUME).enclosed());
    }

    @Test
    void theSkyBoundsTheRoomAndTheDoorwayIsAnOpening() {
        RoomScan.Room r = RoomScan.scan(archedBox(), new Pos(3, 1, 3), RoomScan.DEFAULT_MAX_VOLUME, ROOFED);
        assertTrue(r.enclosed());
        assertEquals(5 * 3 * 5 + 2, r.volume(), "the room and its doorway, nothing outside");
        assertEquals(1, r.doorCount(), "the open cell beyond the doorway, two high, is one opening");
        assertTrue(r.doors().contains(new Pos(7, 1, 3)));
    }

    @Test
    void aStartOutsideTheBoundIsNoRoom() {
        RoomScan.Room r = RoomScan.scan(archedBox(), new Pos(10, 1, 3), RoomScan.DEFAULT_MAX_VOLUME, ROOFED);
        assertFalse(r.enclosed());
        assertTrue(r.interior().isEmpty());
    }

    @Test
    void aSealedRoomIsTheSameEitherWay() {
        RoomTest.Box b = new RoomTest.Box(5, 3, 5);
        RoomScan.Room plain = RoomScan.scan(b, new Pos(3, 1, 3), RoomScan.DEFAULT_MAX_VOLUME);
        RoomScan.Room bound = RoomScan.scan(b, new Pos(3, 1, 3), RoomScan.DEFAULT_MAX_VOLUME, ROOFED);
        assertEquals(plain.interior(), bound.interior());
        assertEquals(plain.doors(), bound.doors());
    }

    @Test
    void aLookThroughTheDoorwayStopsAtTheSky() {
        RoomTest.Box b = archedBox();
        Pos inLine = new Pos(3, 1, 3);
        assertFalse(BuildingRules.closedIn(b, inLine, 32), "the look east runs out the doorway");
        assertTrue(BuildingRules.closedIn(b, inLine, 32, ROOFED));
    }

    @Test
    void aHouseThroughAnArchHasItAsAFrontDoor() {
        HouseScan.House h = HouseScan.scan(archedBox(), new Pos(3, 1, 3), RoomScan.DEFAULT_MAX_VOLUME, ROOFED);
        assertTrue(h.valid());
        assertEquals(1, h.rooms().size());
        assertTrue(h.frontDoors().contains(new Pos(7, 1, 3)));
    }
}
