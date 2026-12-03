package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomTypeRules;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The jail cell (docs/crime/watch.md): a small room with a bed behind iron bars or an iron door. */
class CellRoomTest {
    private static RoomSummary room(int volume, int bars, boolean ironDoor) {
        Map<String, Integer> walls = new HashMap<>(Map.of("stone_bricks", 40));
        if (bars > 0) walls.put("iron_bars", bars);
        if (ironDoor) walls.put("iron_door", 2);
        return new RoomSummary(volume, Map.of("bed", 1), Map.of(), walls, Set.of(), 8, 0, 1, 0);
    }

    @Test
    void aBarredRoomWithABedIsACell() {
        RoomTypeRules.Verdict v = RoomTypeRules.classify(room(18, 4, false));
        assertEquals(RoomType.CELL, v.best());
        assertTrue(v.confident());
        assertEquals(RoomType.CELL, RoomTypeRules.classify(room(18, 1, true)).best(), "an iron door and one bar");
    }

    @Test
    void withoutBarsOrRoomToSpareItIsABedroom() {
        assertEquals(RoomType.BEDROOM, RoomTypeRules.classify(room(18, 0, false)).best());
        assertEquals(RoomType.BEDROOM, RoomTypeRules.classify(room(18, 2, false)).best(), "two bars are a window");
        assertEquals(RoomType.BEDROOM, RoomTypeRules.classify(room(18, 0, true)).best(), "an iron door alone is a lock");
        assertEquals(RoomType.BEDROOM, RoomTypeRules.classify(room(RoomTypeRules.CELL_MAX_VOLUME + 1, 4, true)).best());
    }

    @Test
    void aCellNeedsItsBed() {
        RoomSummary bare = new RoomSummary(18, Map.of(), Map.of(), Map.of("iron_bars", 6), Set.of(), 8, 0, 1, 0);
        assertNotEquals(RoomType.CELL, RoomTypeRules.classify(bare).best());
        assertTrue(RoomTypeRules.NEEDS_FIXTURE.contains(RoomType.CELL), "the judge never names a cell the rules gave nothing");
    }
}
