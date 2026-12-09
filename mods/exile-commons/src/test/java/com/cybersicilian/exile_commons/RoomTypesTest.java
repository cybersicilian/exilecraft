package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile.rules.RoomTraits;
import com.cybersicilian.exile.rules.RoomTyper;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomTypeNeeds;
import com.cybersicilian.exile_commons.room.RoomTypeRules;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The types named for systems that already judge rooms, the home rooms, and the mine (2026-12-09). */
class RoomTypesTest {
    private static RoomSummary room(Map<String, Integer> furniture, Map<String, Integer> traits) {
        return new RoomSummary(40, furniture, Map.of(), Map.of("oak_planks", 60), Set.of(), 12, 2, 1, 0).withTraits(traits);
    }

    private static RoomType best(Map<String, Integer> furniture, Map<String, Integer> traits) {
        return RoomTypeRules.classify(room(furniture, traits)).best();
    }

    @Test
    void workroomFamiliesNameTheirRooms() {
        assertEquals(RoomType.SMITHY, best(Map.of("anvil", 1), Map.of(RoomTraits.workroom("smithy"), 1)));
        assertEquals(RoomType.WEAVING_ROOM, best(Map.of(), Map.of(RoomTraits.workroom("textile"), 2)));
        assertEquals(RoomType.LABORATORY, best(Map.of(), Map.of(RoomTraits.workroom("lab"), 1)));
        assertEquals(RoomType.KITCHEN, best(Map.of("counter", 1), Map.of(RoomTraits.workroom("kitchen"), 1)));
        assertEquals(RoomType.WORKSHOP, RoomType.SMITHY.parent());
    }

    @Test
    void judgedRoomsAreNamedForTheirVerdict() {
        assertEquals(RoomType.CLEAN_ROOM, best(Map.of(), Map.of(RoomTraits.CLEAN, 1)));
        assertEquals(RoomType.APIARY, best(Map.of(), Map.of(RoomTraits.HIVE, 2)));
        assertEquals(RoomType.COLD_STORE, best(Map.of("storage", 2), Map.of(RoomTraits.COLD_STORE, 1)));
        RoomSummary lit = new RoomSummary(60, Map.of(), Map.of(), Map.of(), Set.of(), 12, 0, 1, 8).withTraits(Map.of(RoomTraits.GROW_LIT, 1));
        assertEquals(RoomType.GREENHOUSE, RoomTypeRules.classify(lit).best());
    }

    @Test
    void homeRoomsNeedTheirPieces() {
        assertEquals(RoomType.DINING_ROOM, best(Map.of("table", 1, "seat", 3, "tableware", 2), Map.of()));
        assertNotEquals(RoomType.DINING_ROOM, best(Map.of("table", 1, "seat", 3, "tableware", 2, "bar", 1), Map.of()));
        assertEquals(RoomType.LIBRARY, best(Map.of("shelf", 8, "seat", 1), Map.of()));
        assertNotEquals(RoomType.LIBRARY, best(Map.of("shelf", 3, "seat", 1), Map.of()));
        assertEquals(RoomType.BATHROOM, best(Map.of("sink", 1, "toilet", 1), Map.of()));
        assertEquals(RoomType.STABLE, best(Map.of("trough", 1), Map.of(RoomTraits.ANIMAL, 3)));
        assertNotEquals(RoomType.STABLE, best(Map.of("trough", 1), Map.of(RoomTraits.ANIMAL, 1)));
    }

    @Test
    void aRoughNarrowWayIsAMine() {
        assertEquals(RoomType.MINE, best(Map.of("storage", 1), Map.of(RoomTraits.ROUGH, 90, RoomTraits.NARROW, 100)));
        assertNotEquals(RoomType.MINE, best(Map.of(), Map.of(RoomTraits.ROUGH, 90, RoomTraits.NARROW, 20)));
        assertNotEquals(RoomType.MINE, best(Map.of(), Map.of(RoomTraits.ROUGH, 10, RoomTraits.NARROW, 100)));
    }

    @Test
    void anUntypedRoomSaysWhatItCouldBecome() {
        RoomSummary half = room(Map.of("counter", 1), Map.of());
        List<RoomTyper.Progress> near = RoomTypeNeeds.progress(half, RoomType.UNKNOWN, 2);
        assertFalse(near.isEmpty());
        RoomTyper.Progress kitchen = near.stream().filter(p -> p.type().equals("kitchen")).findFirst().orElseThrow();
        assertEquals(1, kitchen.done());
        assertEquals(2, kitchen.checks().size());
        assertTrue(RoomTypeNeeds.progress(room(Map.of(), Map.of()), RoomType.UNKNOWN, 2).isEmpty());
    }

    @Test
    void aMixedRoomNamesItsRunnerUp() {
        RoomSummary both = room(Map.of("bed", 1, "stove", 1), Map.of());
        RoomType own = RoomTypeRules.classify(both).best();
        assertTrue(RoomTypeNeeds.progress(both, own, 2).stream().anyMatch(RoomTyper.Progress::close));
    }
}
