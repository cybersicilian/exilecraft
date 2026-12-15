package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Whose room (#3249, docs/houses.md § Whose room): what a bedroom is worth to its sleeper, and when an offer is taken. */
class RoomOffersTest {
    private static HomeScore.HouseRoom bedroom(double score) { return new HomeScore.HouseRoom("bedroom", score, true); }

    private static HomeScore.HouseRoom shared(String type, double score) { return new HomeScore.HouseRoom(type, score, false); }

    @Test
    void aBedroomIsWorthItselfAndTheSharedRoomsNotTheNeighboursBedroom() {
        List<HomeScore.HouseRoom> house = List.of(bedroom(10), bedroom(30), shared("kitchen", 8), shared("tavern", 5));
        assertEquals(10 + 8 + 5, HomeScore.ownValue(house, 0), 1e-9, "the plain room's sleeper gains nothing from the fine one");
        assertEquals(30 + 8 + 5, HomeScore.ownValue(house, 1), 1e-9);
    }

    @Test
    void aSecondSharedRoomOfAKindAddsAQuarter() {
        List<HomeScore.HouseRoom> house = List.of(bedroom(10), shared("kitchen", 8), shared("kitchen", 4));
        assertEquals(10 + 8 + 4 * HomeScore.DUPLICATE_SHARE, HomeScore.ownValue(house, 0), 1e-9);
    }

    @Test
    void aHouseWithNoBedroomOfTheirsIsNoHome() {
        assertEquals(0, HomeScore.ownValue(List.of(shared("kitchen", 8)), -1), 1e-9);
    }

    @Test
    void aBetterOrLevelRoomIsTaken() {
        assertFalse(HomeScore.turnsDown(false, true, true, 30, 20));
        assertFalse(HomeScore.turnsDown(false, true, true, 20, 20));
        assertFalse(HomeScore.turnsDown(false, true, true, 20 * HomeScore.WORSE_ROOM, 20), "just inside the margin");
    }

    @Test
    void aPlainlyWorseRoomIsTurnedDown() {
        assertTrue(HomeScore.turnsDown(false, true, true, 10, 20));
    }

    @Test
    void theUnhousedAndAGrownChildAtHomeTakeAnyRoom() {
        assertFalse(HomeScore.turnsDown(true, true, true, 1, 20), "a grown child in their parents' room");
        assertFalse(HomeScore.turnsDown(false, false, false, 1, 0), "no room of their own");
        assertFalse(HomeScore.turnsDown(false, true, false, 1, 20), "no bed recorded");
    }
}
