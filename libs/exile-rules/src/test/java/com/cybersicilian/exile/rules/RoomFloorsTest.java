package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class RoomFloorsTest {
    /** A shell like {@link RoomTest.Box} with steps in it. */
    static final class House implements BlockGrid {
        final RoomTest.Box box;
        final Map<Pos, Step> steps = new HashMap<>();

        House(int w, int h, int d) { box = new RoomTest.Box(w, h, d); }

        void wall(int x, int y, int z) { box.overrides.put(new Pos(x, y, z), Kind.WALL); }

        void step(int x, int y, int z, Step s) { steps.put(new Pos(x, y, z), s); }

        @Override public Kind kind(int x, int y, int z) { return box.kind(x, y, z); }

        @Override public FurnitureSpec furniture(int x, int y, int z) { return box.furniture(x, y, z); }

        @Override public Step step(int x, int y, int z) { return steps.getOrDefault(new Pos(x, y, z), Step.NONE); }
    }

    private static RoomScan.Room scan(House h) { return RoomScan.scan(h, new Pos(1, 1, 1), 4096); }

    private static Storeys storeys(List<RoomFloors.Floor> floors) {
        return Storeys.of(floors.stream().filter(f -> f.kind() == RoomFloors.Kind.FLOOR)
                .collect(Collectors.toMap(RoomFloors.Floor::height, f -> 1, Integer::sum)));
    }

    /** 8x8, 7 high, the west half floored again at 5: an open stair rises along the south wall to it. */
    private static House twoFloors() {
        House h = new House(8, 7, 8);
        for (int x = 1; x <= 4; x++) for (int z = 1; z <= 8; z++) h.wall(x, 4, z);
        for (int i = 0; i < 4; i++) h.step(8 - i, 1 + i, 8, BlockGrid.Step.WEST);
        return h;
    }

    @Test
    void anOpenStairJoinsTwoStoreysInOneRoom() {
        House h = twoFloors();
        RoomScan.Room room = scan(h);
        List<RoomFloors.Floor> floors = RoomFloors.of(h, room);
        Storeys s = storeys(floors);
        assertArrayEquals(new int[] {2, 10}, s.mains());
        assertEquals(4, floors.stream().filter(f -> f.kind() == RoomFloors.Kind.WEST).count());
        assertEquals(32, floors.stream().filter(f -> f.kind() == RoomFloors.Kind.FLOOR && s.at(f.height()) == 1).count());
        assertEquals(64 + 32, room.floorArea());
    }

    @Test
    void aChairIsNotAStair() {
        House h = new House(5, 3, 5);
        h.step(3, 1, 3, BlockGrid.Step.EAST);
        assertTrue(RoomFloors.of(h, scan(h)).stream().allMatch(f -> f.kind() == RoomFloors.Kind.FLOOR));
    }

    @Test
    void platformsAndSlabsArePartLevels() {
        House h = new House(8, 4, 8);
        for (int x = 1; x <= 3; x++) for (int z = 1; z <= 8; z++) h.wall(x, 1, z);       // a dais, a block up
        for (int z = 1; z <= 8; z++) { h.wall(4, 1, z); h.step(4, 1, z, BlockGrid.Step.HALF); }   // and a half step to it
        RoomScan.Room room = RoomScan.scan(h, new Pos(8, 1, 1), 4096);
        List<RoomFloors.Floor> floors = RoomFloors.of(h, room);
        Storeys s = storeys(floors);
        assertEquals(1, s.count());
        assertEquals(Map.of(0, 32, 1, 8, 2, 24), floors.stream().collect(Collectors.toMap(f -> s.offset(f.height()), f -> 1, Integer::sum)));
        assertEquals(64, room.floorArea());
    }

    @Test
    void aLadderIsDrawnWhereItStands() {
        House h = new House(5, 7, 5);
        for (int x = 1; x <= 5; x++) for (int z = 1; z <= 5; z++) if (x != 5 || z != 5) h.wall(x, 4, z);
        for (int y = 1; y <= 4; y++) h.step(5, y, 5, BlockGrid.Step.CLIMB);
        RoomScan.Room below = scan(h);
        List<RoomFloors.Floor> floors = RoomFloors.of(h, below);
        RoomFloors.Floor ladder = floors.stream().filter(f -> f.kind() == RoomFloors.Kind.LADDER).findFirst().orElseThrow();
        assertEquals(new Pos(5, 1, 5), ladder.pos());
        // The ladder hole bounds the room like a doorway: the storey above is a room of its own (Ian, 2026-12-11).
        assertEquals(1, storeys(floors).count());
        assertTrue(below.doors().contains(new Pos(5, 4, 5)));
        assertFalse(below.interior().contains(new Pos(1, 5, 1)));
        RoomScan.Room above = RoomScan.scan(h, new Pos(1, 5, 1), 4096);
        assertTrue(above.enclosed());
        assertFalse(above.interior().contains(new Pos(1, 1, 1)));
    }

    @Test
    void aRoomsOwnHeightIsNoFloorHole() {
        House h = new House(5, 7, 5);   // one tall room: no layer of it is ringed by floor
        assertEquals(5 * 7 * 5, scan(h).interior().size());
    }

    @Test
    void floorsGoWithTheStoreyTheyAreNearest() {
        Storeys s = Storeys.of(Map.of(0, 40, 4, 9, 8, 30, 6, 5, -2, 6, 20, 2));
        assertArrayEquals(new int[] {0, 8}, s.mains());
        assertEquals(0, s.at(-2));
        assertEquals(0, s.at(4));
        assertEquals(1, s.at(6));   // sunk one block from the floor above
        assertEquals(1, s.at(20));  // a ledge high up is no storey
        assertEquals(-2, s.offset(-2));
    }
}
