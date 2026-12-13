package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.GrowRoom.Place;
import com.cybersicilian.exile.rules.GrowRoom.Spec;
import com.cybersicilian.exile.rules.GrowRoom.Test;
import com.cybersicilian.exile.rules.GrowRoom.Verdict;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

class GrowRoomTest {
    static final Spec SPEC = Spec.DEFAULT;
    static final CleanRoom.Spec CLEAN = new CleanRoom.Spec(2, 64, 0.8, "cleanroom", Set.of("encased_fan"), List.of("glass"));

    /** A closed room of {@code floor} columns, 2 high, with {@code lamps} lit grow lights and the given shell. */
    static RoomSummary room(boolean enclosed, int floor, int lamps, int doors, Map<String, Integer> shell) {
        RoomClimate.Effects fx = new RoomClimate.Effects(enclosed, floor * 2, floor, 0, 0, 0, floor, 0, 4, 0.5, lamps);
        return new RoomSummary(floor * 2, Map.of(), Map.of(), shell, Set.of(), 12, 0, doors, floor, fx);
    }

    static RoomSummary room(int floor, int lamps) { return room(true, floor, lamps, 1, Map.of("stone", 60)); }

    @org.junit.jupiter.api.Test
    void oneLampPer16FloorColumnsAtLeastOne() {
        assertEquals(1, GrowRoom.lampsNeeded(0, SPEC));
        assertEquals(1, GrowRoom.lampsNeeded(1, SPEC));
        assertEquals(1, GrowRoom.lampsNeeded(16, SPEC));   // a 4x4 patch per lamp
        assertEquals(2, GrowRoom.lampsNeeded(17, SPEC));
        assertEquals(6, GrowRoom.lampsNeeded(81, SPEC));   // a 9x9 room needs 6
    }

    @org.junit.jupiter.api.Test
    void theSkyFailsSunlessDarkAndOffSeason() {
        assertEquals(Set.of(), GrowRoom.needs(new Place(false, 15, false), SPEC), "an open field in season needs nothing");
        assertEquals(Set.of(), GrowRoom.needs(new Place(false, 10, false), SPEC), "sky light 10 is enough");
        assertEquals(Set.of(Test.LIT), GrowRoom.needs(new Place(false, 9, false), SPEC), "a cellar");
        assertEquals(Set.of(Test.LIT), GrowRoom.needs(new Place(true, 15, false), SPEC), "the Otherside");
        assertEquals(Set.of(Test.LIT), GrowRoom.needs(new Place(false, 15, true), SPEC), "out of season");
    }

    @org.junit.jupiter.api.Test
    void inVacuumAnAirlockedRoomGrowsAndAThirdDoorStopsIt() {
        // #1075: the Moon is sunlit but airless, so a crop needs SEALED, the clean room's own test (two doors at most).
        Place moon = new Place(false, 15, false, true);
        assertEquals(Set.of(Test.SEALED), GrowRoom.needs(moon, SPEC));
        Set<Test> needs = GrowRoom.needs(moon, SPEC);
        assertTrue(GrowRoom.judge(room(true, 16, 0, 2, Map.of("stone", 60)), needs, SPEC, CLEAN).passes(), "an airlock");
        assertEquals(Optional.of(Test.SEALED), GrowRoom.judge(room(true, 16, 0, 3, Map.of("stone", 60)), needs, SPEC, CLEAN).failed(),
                "a third door");
        assertEquals(Optional.of(Test.SEALED), GrowRoom.judge(room(false, 16, 0, 0, Map.of()), needs, SPEC, CLEAN).failed(), "open");
        assertTrue(CleanRoom.sealed(room(true, 16, 0, 2, Map.of("stone", 60)), CLEAN));
        assertFalse(CleanRoom.sealed(room(true, 16, 0, 3, Map.of("stone", 60)), CLEAN), "the home rule reads the same test");
        assertEquals(Set.of(Test.LIT, Test.SEALED), GrowRoom.needs(new Place(false, 4, false, true), SPEC), "a dark moon cave");
    }

    @org.junit.jupiter.api.Test
    void unlitRoomFailsLitAndEnoughLampsPass() {
        Set<Test> lit = EnumSet.of(Test.LIT);
        Verdict dark = GrowRoom.judge(room(16, 0), lit, SPEC, CLEAN);
        assertEquals(Optional.of(Test.LIT), dark.failed());
        assertEquals(0, dark.lamps());
        assertEquals(1, dark.lampsNeeded());

        assertTrue(GrowRoom.judge(room(16, 1), lit, SPEC, CLEAN).passes());
        assertFalse(GrowRoom.judge(room(81, 5), lit, SPEC, CLEAN).passes(), "a 9x9 room with 5 lamps is short one");
        assertTrue(GrowRoom.judge(room(81, 6), lit, SPEC, CLEAN).passes());
    }

    @org.junit.jupiter.api.Test
    void anOpenRoomIsNeverLit() {
        Verdict v = GrowRoom.judge(room(false, 16, 4, 0, Map.of()), EnumSet.of(Test.LIT), SPEC, CLEAN);
        assertEquals(Optional.of(Test.LIT), v.failed(), "lamps under the open sky make no room");
        assertFalse(GrowRoom.lit(RoomClimate.Effects.NONE, SPEC));
    }

    @org.junit.jupiter.api.Test
    void noRoomFailsTheFirstNeed() {
        assertEquals(Optional.of(Test.LIT), GrowRoom.judge(null, EnumSet.of(Test.LIT, Test.SEALED), SPEC, CLEAN).failed());
        assertEquals(Optional.of(Test.SEALED), GrowRoom.judge(null, EnumSet.of(Test.SEALED), SPEC, CLEAN).failed());
    }

    @org.junit.jupiter.api.Test
    void noNeedsPassWithoutAScan() {
        assertTrue(GrowRoom.judge(null, Set.of(), SPEC, CLEAN).passes());
        assertTrue(GrowRoom.judge(room(16, 0), Set.of(), SPEC, CLEAN).passes());
    }

    @org.junit.jupiter.api.Test
    void sealedAndFilteredAreTheCleanRoomsTests() {
        Set<Test> all = EnumSet.allOf(Test.class);
        // 16 columns, 32 open blocks: one filter; 3 doors is one too many for an airlock.
        RoomSummary leaky = room(true, 16, 1, 3, Map.of("stone", 60, "encased_fan", 1));
        assertEquals(Optional.of(Test.SEALED), GrowRoom.judge(leaky, all, SPEC, CLEAN).failed());

        RoomSummary unfiltered = room(true, 16, 1, 2, Map.of("stone", 60));
        assertEquals(Optional.of(Test.FILTERED), GrowRoom.judge(unfiltered, all, SPEC, CLEAN).failed());

        RoomSummary greenhouse = room(true, 16, 1, 2, Map.of("stone", 60, "encased_fan", 1));
        assertTrue(GrowRoom.judge(greenhouse, all, SPEC, CLEAN).passes(), "crops and stone walls are fine: no SURFACES test");
    }

    @org.junit.jupiter.api.Test
    void testsAreCheckedInOrder() {
        RoomSummary darkLeaky = room(true, 16, 0, 3, Map.of("stone", 60));
        assertEquals(Optional.of(Test.LIT), GrowRoom.judge(darkLeaky, EnumSet.allOf(Test.class), SPEC, CLEAN).failed());
        assertEquals(Optional.of(Test.SEALED),
                GrowRoom.judge(darkLeaky, EnumSet.of(Test.SEALED, Test.FILTERED), SPEC, CLEAN).failed());
    }

    @org.junit.jupiter.api.Test
    void effectsWithoutLampsCountNone() {
        assertEquals(0, new RoomClimate.Effects(true, 32, 16, 0, 0, 0, 0, 0, 0, 0.5).lamps());
        assertEquals(0, RoomClimate.Effects.NONE.lamps());
    }

    @org.junit.jupiter.api.Test
    void carbonDioxideFeedsALitRoomUpToItsFullShare() {
        // #3120: clean air feeds nothing; one fire's worth feeds fully; more than that feeds no more.
        GrowRoom.Carbon c = GrowRoom.Carbon.DEFAULT;
        assertEquals(0, GrowRoom.carbonFeed(0, c));
        assertEquals(0, GrowRoom.carbonFeed(-3, c));
        assertEquals(c.bonus() / 2, GrowRoom.carbonFeed(c.fullAt() / 2, c), 1e-9);
        assertEquals(c.bonus(), GrowRoom.carbonFeed(c.fullAt(), c), 1e-9);
        assertEquals(c.bonus(), GrowRoom.carbonFeed(c.fullAt() * 40, c), 1e-9);
        assertEquals(1, new GrowRoom.Carbon(10, 7, -2).bonus(), "a chance is at most whole");
        assertEquals(0, new GrowRoom.Carbon(10, 0.5, -2).uptake(), "a room never gives carbon dioxide back");
    }
}
