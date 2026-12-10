package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class BuildingRulesTest {
    @Test
    void theMostTellingRoomNamesTheBuilding() {
        assertEquals("tavern", BuildingRules.kind(List.of("bedroom", "bedroom", "kitchen", "tavern")));
        assertEquals("town_hall", BuildingRules.kind(List.of("tavern", "town_hall")));
        assertEquals(BuildingRules.HOUSE, BuildingRules.kind(List.of("storehouse", "bedroom", "study")));
        assertEquals("storehouse", BuildingRules.kind(List.of("unknown", "storehouse")));
        assertEquals(BuildingRules.BUILDING, BuildingRules.kind(List.of("unknown")));
        assertEquals(BuildingRules.BUILDING, BuildingRules.kind(List.of()));
    }

    @Test
    void theTownKeepsItsCivicBuildings() {
        assertTrue(BuildingRules.civic("guardhouse"));
        assertFalse(BuildingRules.civic("tavern"));
        assertFalse(BuildingRules.civic(BuildingRules.HOUSE));
    }

    private static HouseTest.Block room() {
        HouseTest.Block b = new HouseTest.Block();
        b.carve(5, 5, 5, 9, 8, 9);
        return b;
    }

    @Test
    void aRoomIsClosedInAndTheOpenIsNot() {
        HouseTest.Block b = room();
        assertTrue(BuildingRules.closedIn(b, new Pos(7, 5, 7), 32));
        assertFalse(BuildingRules.closedIn(b, new Pos(-20, 5, -20), 16));
        b.carve(10, 5, 7, 20, 6, 7);   // a passage straight out to the open
        assertFalse(BuildingRules.closedIn(b, new Pos(7, 5, 7), 32));
    }

    @Test
    void aBuildingHasADoorAndWorkedWalls() {
        HouseTest.Block b = room();
        assertFalse(BuildingRules.built(HouseScan.scan(b, new Pos(7, 5, 7), RoomScan.DEFAULT_MAX_VOLUME)), "no door");
        b.door(10, 5, 7);
        assertTrue(BuildingRules.built(HouseScan.scan(b, new Pos(7, 5, 7), RoomScan.DEFAULT_MAX_VOLUME)));
        BlockGrid raw = new BlockGrid() {   // the same room, its walls bare ground
            @Override
            public Kind kind(int x, int y, int z) { return b.kind(x, y, z); }

            @Override
            public boolean unworked(int x, int y, int z) { return true; }
        };
        assertFalse(BuildingRules.built(HouseScan.scan(raw, new Pos(7, 5, 7), RoomScan.DEFAULT_MAX_VOLUME)), "dug from the ground");
    }
}
