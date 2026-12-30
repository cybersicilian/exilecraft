package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class HouseTest {
    @Test void oneHallServesEachBedroomOnce() {
        var hall=new HomeScore.HouseRoom("town_hall",8,false);
        var first=new HomeScore.HouseRoom("bedroom",4,true);
        var second=new HomeScore.HouseRoom("bedroom",6,true);
        assertEquals(12,HomeScore.withHall(List.of(first,second),0,hall));
        assertEquals(14,HomeScore.withHall(List.of(first,second),1,hall));
        assertEquals(12,HomeScore.withHall(List.of(first,hall),0,hall));
        assertEquals(4,HomeScore.withHall(List.of(first),0,second));
    }

    /** Solid inside [0..20]^3 except carved boxes; open air outside it. */
    static final class Block implements BlockGrid {
        final Set<Pos> open = new HashSet<>();
        final Map<Pos, Kind> special = new HashMap<>();
        final Map<Pos, FurnitureSpec> furniture = new HashMap<>();

        void carve(int x0, int y0, int z0, int x1, int y1, int z1) {
            for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) open.add(new Pos(x, y, z));
        }

        void door(int x, int y, int z) { special.put(new Pos(x, y, z), Kind.DOOR); special.put(new Pos(x, y + 1, z), Kind.DOOR); }

        @Override
        public Kind kind(int x, int y, int z) {
            Pos p = new Pos(x, y, z);
            if (special.containsKey(p)) return special.get(p);
            if (x < 0 || y < 0 || z < 0 || x > 20 || y > 20 || z > 20) return Kind.OPEN;
            return open.contains(p) ? Kind.OPEN : Kind.WALL;
        }

        @Override
        public FurnitureSpec furniture(int x, int y, int z) { return furniture.get(new Pos(x, y, z)); }
    }

    static final FurnitureSpec BED = new FurnitureSpec("bed", "bed", 10, "bedroom", 0);
    static final FurnitureSpec STOVE = new FurnitureSpec("stove", "stove", 8, "kitchen", 0);
    static final FurnitureSpec LAMP = new FurnitureSpec("lamp", "lamp", 2, "any", 0);

    /** Two 5x3x5 rooms side by side with a door between, and a front door from the first to the edge of the block. */
    static Block twoRooms() {
        Block b = new Block();
        b.carve(1, 1, 1, 5, 3, 5);
        b.carve(7, 1, 1, 11, 3, 5);
        b.door(6, 1, 3);
        b.carve(0, 1, 3, 0, 2, 3); // a passage to the outside edge...
        b.door(0, 1, 3);           // ...closed by the front door
        b.furniture.put(new Pos(2, 1, 2), BED);
        b.furniture.put(new Pos(8, 1, 2), STOVE);
        b.special.put(new Pos(3, 3, 3), BlockGrid.Kind.LIGHT);
        b.special.put(new Pos(9, 3, 3), BlockGrid.Kind.LIGHT);
        return b;
    }

    @Test
    void doorsJoinRoomsIntoOneHouse() {
        HouseScan.House h = HouseScan.scan(twoRooms(), new Pos(2, 1, 2), RoomScan.DEFAULT_MAX_VOLUME);
        assertTrue(h.valid());
        assertEquals(2, h.rooms().size());
        assertEquals(75, h.rooms().get(0).volume());
        assertTrue(h.frontDoors().stream().anyMatch(p -> p.x() == 0), "the outer door is a front door");
        assertTrue(h.frontDoors().stream().noneMatch(p -> p.x() == 6), "the inner door is not");
        assertArrayEquals(new int[] {1, 1, 1, 11, 3, 5}, h.bounds());
    }

    @Test
    void openRoomMakesNoHouse() {
        Block b = twoRooms();
        b.special.put(new Pos(3, 4, 3), BlockGrid.Kind.OPEN);
        b.carve(3, 4, 3, 3, 20, 3); // a chimney to the sky
        assertFalse(HouseScan.scan(b, new Pos(2, 1, 2), RoomScan.DEFAULT_MAX_VOLUME).valid());
    }

    @Test
    void aStoreyThroughALadderHoleJoinsTheHouse() {
        Block b = new Block();
        b.carve(1, 1, 1, 5, 3, 5);
        b.carve(1, 5, 1, 5, 7, 5);
        b.carve(5, 4, 5, 5, 4, 5); // a ladder hole in the corner of the floor between them
        HouseScan.House h = HouseScan.scan(b, new Pos(2, 1, 2), RoomScan.DEFAULT_MAX_VOLUME);
        assertTrue(h.valid());
        assertEquals(2, h.rooms().size(), "each storey is a room of its own");
        assertEquals(75, h.rooms().get(0).volume());
        assertEquals(75, h.rooms().get(1).volume());
        assertTrue(h.frontDoors().isEmpty(), "a hole between storeys is no front door");
    }

    @Test
    void aBackRoomOpenToTheSkyIsOutdoors() {
        Block b = twoRooms();
        b.carve(8, 4, 4, 8, 20, 4); // the second room's chimney: no door closes it, so that room is outdoors
        HouseScan.House h = HouseScan.scan(b, new Pos(2, 1, 2), RoomScan.DEFAULT_MAX_VOLUME);
        assertTrue(h.valid());
        assertEquals(1, h.rooms().size());
        assertTrue(h.frontDoors().stream().anyMatch(p -> p.x() == 6), "the door to it is a front door now");
    }

    @Test
    void planHasOneCellPerColumn() {
        HouseScan.House h = HouseScan.scan(twoRooms(), new Pos(2, 1, 2), RoomScan.DEFAULT_MAX_VOLUME);
        int[] plan = HouseScan.plan(h.rooms().get(0), 1, 1);
        assertEquals(25, plan.length);
        assertEquals(0, plan[0]);
    }

    @Test
    void varietyBeatsRepetitionAndABedIsNeeded() {
        var bed = new HomeScore.HouseRoom("bedroom", 20, true);
        var kitchen = new HomeScore.HouseRoom("kitchen", 20, false);
        var bed2 = new HomeScore.HouseRoom("bedroom", 20, true);
        double varied = HomeScore.houseScore(List.of(bed, kitchen));
        double same = HomeScore.houseScore(List.of(bed, bed2));
        assertEquals(40, varied, 1e-9);
        assertEquals(25, same, 1e-9);
        assertEquals(20 + 5, HomeScore.houseScore(List.of(bed, bed2, new HomeScore.HouseRoom("bedroom", 20, true))), 1e-9);
        assertEquals(0, HomeScore.houseScore(List.of(kitchen)), "no bed, no home");
    }

    @Test
    void kitchenScoresWithoutASeat() {
        HouseScan.House h = HouseScan.scan(twoRooms(), new Pos(2, 1, 2), RoomScan.DEFAULT_MAX_VOLUME);
        RoomScan.Room kitchen = h.rooms().get(1);
        assertFalse(HomeScore.valid(kitchen));
        assertTrue(HomeScore.houseRoomScore(kitchen, 0) > 0);
    }

    @Test
    void hintTyperPicksTheMostCommonHint() {
        RoomSummary s = new RoomSummary(60, Map.of("stove", 1), Map.of("kitchen", 2, "any", 5), Map.of(), Set.of(), 8, 0, 1, 0);
        assertEquals("kitchen", RoomTyper.HINTS.type(s, 0, "minecraft:overworld", null).type());
    }

    @Test
    void fromFirstMatchesScan() {
        BlockGrid grid = twoRooms();
        Pos start = new Pos(2, 1, 2);
        HouseScan.House full = HouseScan.scan(grid, start, RoomScan.DEFAULT_MAX_VOLUME);
        RoomScan.Room first = RoomScan.scan(grid, start, RoomScan.DEFAULT_MAX_VOLUME);
        HouseScan.House reused = HouseScan.fromFirst(grid, first, RoomScan.DEFAULT_MAX_VOLUME);
        assertEquals(full.rooms().size(), reused.rooms().size());
        assertEquals(full.interior(), reused.interior());
        assertEquals(full.frontDoors(), reused.frontDoors());
    }
}
