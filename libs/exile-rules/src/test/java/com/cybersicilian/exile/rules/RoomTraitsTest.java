package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RoomTraitsTest {
    /** A box of open cells {@code w} by {@code d}, {@code h} high, walls counted as given. */
    private static RoomScan.Room box(int w, int d, int h, int walls, int unworked) {
        Set<Pos> cells = new HashSet<>();
        for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) for (int y = 0; y < h; y++) cells.add(new Pos(x, y, z));
        return new RoomScan.Room(true, cells, List.of(), List.of(), 0, List.of(), w * d, walls, unworked);
    }

    @Test
    void aOneWideTunnelIsNarrowAndARoomIsNot() {
        assertEquals(100, RoomTraits.shape(box(1, 12, 2, 60, 60)).get(RoomTraits.NARROW));
        assertEquals(100, RoomTraits.shape(box(2, 12, 2, 60, 60)).get(RoomTraits.NARROW));
        assertEquals(0, RoomTraits.shape(box(5, 5, 3, 60, 0)).get(RoomTraits.NARROW));
    }

    @Test
    void roughIsTheShareOfBareWalls() {
        assertEquals(75, RoomTraits.shape(box(3, 3, 2, 40, 30)).get(RoomTraits.ROUGH));
        assertTrue(!RoomTraits.shape(box(3, 3, 2, 0, 0)).containsKey(RoomTraits.ROUGH));
    }

    @Test
    void traitsJoinTheFingerprintAndTheLargerCountWins() {
        RoomSummary plain = new RoomSummary(20, Map.of(), Map.of(), Map.of(), Set.of(), 8, 0, 1, 0);
        RoomSummary smithy = plain.withTraits(Map.of(RoomTraits.workroom("smithy"), 1));
        assertEquals(1, smithy.trait("workroom/smithy"));
        assertTrue(!plain.fingerprint().equals(smithy.fingerprint()));
        assertEquals(3, smithy.withTraits(Map.of("workroom/smithy", 3)).withTraits(Map.of("workroom/smithy", 2)).trait("workroom/smithy"));
    }
}
