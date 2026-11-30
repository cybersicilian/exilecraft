package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.CleanRoom.Spec;
import com.cybersicilian.exile.rules.CleanRoom.Test;
import com.cybersicilian.exile.rules.CleanRoom.Verdict;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

class CleanRoomTest {
    static final Spec SPEC = new Spec(2, 64, 0.8, "cleanroom", Set.of("encased_fan"),
            List.of("*_concrete", "glass", "*_glass", "*glass_pane", "plastic_block", "*sheet_metal", "iron_block"));

    /** A 6x4x4 room (96 open blocks) with the given shell materials. */
    static RoomSummary room(boolean enclosed, int doors, int crops, Map<String, Integer> materials, Map<String, Integer> hints) {
        RoomClimate.Effects fx = new RoomClimate.Effects(enclosed, 96, 24, 0, 0, 0, crops, 0, 1, 0.5);
        return new RoomSummary(96, Map.of(), hints, materials, Set.of(), 12, 4, doors, crops, fx);
    }

    /** A sealed plastic room with two fans in its walls: everything a clean room needs. */
    static Map<String, Integer> plasticShell() {
        Map<String, Integer> m = new HashMap<>();
        m.put("plastic_block", 150);
        m.put("white_concrete", 20);
        m.put("glass_pane", 8);
        m.put("iron_door", 2);
        m.put("encased_fan", 2);
        return m;
    }

    @org.junit.jupiter.api.Test
    void sealedFilteredPlasticRoomIsClean() {
        Verdict v = CleanRoom.judge(room(true, 1, 0, plasticShell(), Map.of()), SPEC);
        assertTrue(v.clean());
        assertEquals(2, v.filters());
        assertEquals(2, v.filtersNeeded()); // 96 open blocks at 64 per filter
        assertEquals(178.0 / 180.0, v.share(), 1e-9);
    }

    @org.junit.jupiter.api.Test
    void openRoomOrManyDoorsIsNotSealed() {
        assertEquals(Optional.of(Test.SEALED), CleanRoom.judge(room(false, 1, 0, plasticShell(), Map.of()), SPEC).failed());
        assertEquals(Optional.of(Test.SEALED), CleanRoom.judge(room(true, 3, 0, plasticShell(), Map.of()), SPEC).failed());
        assertTrue(CleanRoom.judge(room(true, 2, 0, plasticShell(), Map.of()), SPEC).clean()); // an airlock
    }

    @org.junit.jupiter.api.Test
    void filtersScaleWithVolume() {
        Map<String, Integer> oneFan = plasticShell();
        oneFan.put("encased_fan", 1);
        Verdict v = CleanRoom.judge(room(true, 1, 0, oneFan, Map.of()), SPEC);
        assertEquals(Optional.of(Test.FILTERED), v.failed());
        assertEquals(1, v.filters());
        // A filter standing inside the room (furniture with the cleanroom hint) counts as well.
        assertTrue(CleanRoom.judge(room(true, 1, 0, oneFan, Map.of("cleanroom", 1)), SPEC).clean());
        // Even a tiny room needs one.
        RoomSummary closet = new RoomSummary(8, Map.of(), Map.of(), Map.of("plastic_block", 24), Set.of(), 12, 0, 1, 0,
                new RoomClimate.Effects(true, 8, 4, 0, 0, 0, 0, 0, 1, 0.5));
        assertEquals(1, CleanRoom.judge(closet, SPEC).filtersNeeded());
        assertEquals(Optional.of(Test.FILTERED), CleanRoom.judge(closet, SPEC).failed());
    }

    @org.junit.jupiter.api.Test
    void dirtyWallsOrCropsFailSurfaces() {
        Map<String, Integer> planks = plasticShell();
        planks.put("oak_planks", 60);
        Verdict v = CleanRoom.judge(room(true, 1, 0, planks, Map.of()), SPEC);
        assertEquals(Optional.of(Test.SURFACES), v.failed());
        assertEquals(178.0 / 240.0, v.share(), 1e-9);
        assertEquals(Optional.of(Test.SURFACES), CleanRoom.judge(room(true, 1, 3, plasticShell(), Map.of()), SPEC).failed());
    }

    @org.junit.jupiter.api.Test
    void testsRunInBuildOrder() {
        // Open, unfiltered and dirty: the first failure named is the seal.
        Verdict v = CleanRoom.judge(room(false, 4, 2, Map.of("dirt", 100), Map.of()), SPEC);
        assertEquals(Optional.of(Test.SEALED), v.failed());
        assertEquals("sealed", v.failed().orElseThrow().id());
    }

    @org.junit.jupiter.api.Test
    void globsMatchBlockPaths() {
        assertTrue(SPEC.isClean("white_concrete"));
        assertFalse(SPEC.isClean("white_concrete_powder"));
        assertTrue(SPEC.isClean("glass"));
        assertTrue(SPEC.isClean("tinted_glass"));
        assertTrue(SPEC.isClean("red_stained_glass_pane"));
        assertTrue(SPEC.isClean("steel_sheet_metal"));
        assertFalse(SPEC.isClean("dirt"));
        assertTrue(CleanRoom.glob("a*b*c", "aXXbYc"));
        assertFalse(CleanRoom.glob("a*b*c", "aXXbY"));
    }
}
