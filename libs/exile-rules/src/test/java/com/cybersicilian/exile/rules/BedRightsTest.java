package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class BedRightsTest {
    private static final Pos BED = new Pos(2, 1, 2), NEXT_ROOM = new Pos(8, 1, 2);

    private static HouseScan.House house(HouseTest.Block b) {
        return HouseScan.scan(b, BED, RoomScan.DEFAULT_MAX_VOLUME);
    }

    @Test
    void aHouseWithNoBedOfOthersIsYours() {
        HouseScan.House h = house(HouseTest.twoRooms());
        assertFalse(BedRights.worldMade(h, BED, Map.of()));
        assertFalse(BedRights.slept(BedRights.firstRoom(h), BED, Map.of(), 10));
        Map<Pos, Long> elsewhere = Map.of(new Pos(40, 1, 40), BedRights.ALWAYS);
        assertFalse(BedRights.worldMade(h, BED, elsewhere), "a bed in another building says nothing of this one");
    }

    @Test
    void aBedTheWorldMadeKeepsTheWholeBuildingWhereverYoursStands() {
        Map<Pos, Long> found = Map.of(NEXT_ROOM, BedRights.ALWAYS);
        assertTrue(BedRights.worldMade(house(HouseTest.twoRooms()), BED, found), "your bed in another of its rooms");
    }

    @Test
    void breakingItAndPuttingItBackChangesNothing() {
        HouseTest.Block b = HouseTest.twoRooms();
        Map<Pos, Long> found = Map.of(BED, BedRights.ALWAYS);
        assertTrue(BedRights.worldMade(house(b), BED, found));
        b.furniture.remove(BED);                                    // broken...
        Pos moved = new Pos(4, 1, 4);
        b.furniture.put(moved, HouseTest.BED);                      // ...and put across the room
        assertTrue(BedRights.worldMade(house(b), moved, found));
        b.special.put(BED, BlockGrid.Kind.WALL);                    // a block where it stood
        assertTrue(BedRights.worldMade(HouseScan.scan(b, moved, RoomScan.DEFAULT_MAX_VOLUME), moved, found));
    }

    @Test
    void aBedInTheOpenIsStillTheirs() {
        HouseScan.House none = new HouseScan.House(java.util.List.of(), java.util.List.of());
        assertTrue(BedRights.worldMade(none, BED, Map.of(BED, BedRights.ALWAYS)));
        assertTrue(BedRights.slept(BedRights.firstRoom(none), BED, Map.of(BED, 12L), 10));
    }

    @Test
    void aTownspersonsBedKeepsItsRoomForAWeekNotTheHouse() {
        HouseScan.House h = house(HouseTest.twoRooms());
        Map<Pos, Long> here = Map.of(new Pos(4, 1, 4), 10L), next = Map.of(NEXT_ROOM, 10L);
        assertTrue(BedRights.slept(BedRights.firstRoom(h), BED, here, 10));
        assertFalse(BedRights.slept(BedRights.firstRoom(h), BED, here, 11), "a week on, the room is free");
        assertFalse(BedRights.slept(BedRights.firstRoom(h), BED, next, 10), "a lodger in the next room");
        assertFalse(BedRights.worldMade(h, BED, here), "a house with townsfolk in it isn't the world's");
    }

    @Test
    void aBedTheWorldMadeIsNotSleptInForThat() {
        HouseScan.House h = house(HouseTest.twoRooms());
        Map<Pos, Long> made = Map.of(BED, BedRights.ALWAYS);
        assertFalse(BedRights.slept(BedRights.firstRoom(h), BED, made, 10), "an inn's free bed is free to let");
        Map<Pos, Long> nights = Map.of(BED, BedRights.ALWAYS, new Pos(2, 2, 2), 12L);
        assertTrue(BedRights.slept(BedRights.firstRoom(h), BED, nights, 10), "a night kept beside it holds its room");
        assertTrue(BedRights.worldMade(h, BED, nights), "the nights don't unmake the world's bed");
    }

    @Test
    void aLeaseHoldsForItsRoomAndRunsOn() {
        java.util.Set<Pos> room = BedRights.firstRoom(house(HouseTest.twoRooms()));
        assertTrue(BedRights.inRoom(room, BED, new Pos(4, 1, 4)), "the bed moved across the rented room");
        assertFalse(BedRights.inRoom(room, BED, NEXT_ROOM), "the room next door isn't rented");
        assertEquals(16, BedRights.leaseUntil(0, 10, 7), "seven days, today the first");
        assertEquals(23, BedRights.leaseUntil(16, 10, 7), "a week more on top of one that runs");
    }
}
