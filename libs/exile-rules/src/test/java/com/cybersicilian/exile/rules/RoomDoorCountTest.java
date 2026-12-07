package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** A door counts once whatever its height (Room scan counts door blocks): two-high doors and roof hatches. */
class RoomDoorCountTest {
    @Test
    void aTwoHighDoorIsOneDoor() {
        RoomTest.Box box = new RoomTest.Box(5, 3, 5);
        box.overrides.put(new Pos(0, 1, 3), BlockGrid.Kind.DOOR);
        box.overrides.put(new Pos(0, 2, 3), BlockGrid.Kind.DOOR);
        RoomScan.Room room = RoomScan.scan(box, new Pos(1, 1, 3), RoomScan.DEFAULT_MAX_VOLUME);
        assertEquals(2, room.doors().size(), "both cells are still listed");
        assertEquals(1, room.doorCount());
    }

    @Test
    void separateDoorsCountApart() {
        RoomTest.Box box = new RoomTest.Box(5, 3, 5);
        box.overrides.put(new Pos(0, 1, 3), BlockGrid.Kind.DOOR);
        box.overrides.put(new Pos(0, 2, 3), BlockGrid.Kind.DOOR);
        box.overrides.put(new Pos(6, 1, 2), BlockGrid.Kind.DOOR);   // a second door in the far wall
        box.overrides.put(new Pos(6, 1, 3), BlockGrid.Kind.DOOR);   // its double, side by side: a door of its own
        box.overrides.put(new Pos(3, 4, 3), BlockGrid.Kind.DOOR);   // a roof hatch
        RoomScan.Room room = RoomScan.scan(box, new Pos(1, 1, 3), RoomScan.DEFAULT_MAX_VOLUME);
        assertEquals(4, room.doorCount());
    }
}
