package com.cybersicilian.exile_core.client.keys;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class KeyMovesTest {
    private static final String JOURNAL = "key.exile_core.ledger";
    private static final String HOW_TO = "key.exile_core.how_to";
    private static final String FILTER = "key.avaritia.filter";

    @Test void oldDefaultsMoveOnceAndLeaveTheBookAndCardsAlone() throws IOException {
        var moves = KeyMoves.read();
        Map<String, String> keys = new HashMap<>();
        moves.forEach((k, v) -> keys.put(k, v.from()));
        keys.put(JOURNAL, "key.keyboard.j:NONE");
        keys.put(HOW_TO, "key.keyboard.h:NONE");
        var changes = KeyMoves.changes(keys, moves);
        assertEquals(moves.size(), changes.size());
        assertTrue(changes.containsKey(FILTER));
        keys.putAll(changes);
        assertEquals(keys.size(), keys.values().stream().distinct().count());
        assertEquals("key.keyboard.j:NONE", keys.get(JOURNAL));
        assertEquals("key.keyboard.h:NONE", keys.get(HOW_TO));
        assertTrue(KeyMoves.changes(keys, moves).isEmpty());
    }

    @Test void plainKeysFromOlderProfilesAlsoMove() throws IOException {
        var moves = KeyMoves.read();
        Map<String, String> keys = new HashMap<>();
        moves.forEach((name, move) -> keys.put(name, move.from().split(":")[0] + ":NONE"));
        keys.put(JOURNAL, "key.keyboard.j:NONE");
        keys.put(HOW_TO, "key.keyboard.h:NONE");
        var changes = KeyMoves.changes(keys, moves);
        assertEquals("key.keyboard.right.bracket:SHIFT", changes.get("key.goety.witch.brewCircle"));
        assertEquals("key.keyboard.u:ALT", changes.get("key.jetpack.toggle_hover.description"));
        assertEquals(moves.size(), changes.size());
    }

    @Test void respectCustomKeysUnboundActionsAndOccupiedDestinations() throws IOException {
        var moves = KeyMoves.read();
        Map<String, String> keys = new HashMap<>();
        keys.put(HOW_TO, "key.keyboard.h:NONE");
        keys.put(FILTER, "key.keyboard.h:NONE");
        keys.put("custom", moves.get(FILTER).to());
        keys.put("key.goety.mount.freeRoam", "key.keyboard.unknown:NONE");
        keys.put("key.minetorio.follow_ground", "key.keyboard.h:CONTROL");
        keys.put(JOURNAL, "key.keyboard.z:NONE");
        keys.put("key.minetorio.belt_planner", "key.keyboard.j:NONE");
        assertTrue(KeyMoves.changes(keys, moves).isEmpty());
    }
}
