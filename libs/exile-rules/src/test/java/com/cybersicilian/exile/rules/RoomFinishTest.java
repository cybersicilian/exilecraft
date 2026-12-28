package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Fixed bedroom, one window, one light. Data equivalence is checked by catalogue_groups.py. */
class RoomFinishTest {
    private RoomScore score(String finish, int unlock, int bed, int windows) {
        List<RoomScan.Placed> pieces = List.of(
                piece(finish, "bed", bed, unlock, 0), piece(finish, "seat", 4, unlock, 1),
                piece(finish, "lamp", 2, unlock, 2), piece(finish, "table", 4, unlock, 3));
        var glass = windows == 1 ? List.of(new Pos(1, 2, 0)) : List.<Pos>of();
        return RoomScore.of(new RoomScan.Room(true, Set.of(), List.of(), glass, 1, pieces, 24, 48, 0), 0);
    }

    private RoomScan.Placed piece(String id, String category, int value, int act, int x) {
        return new RoomScan.Placed(new Pos(x, 1, 2), new FurnitureSpec(id + category, category, value, "any", act));
    }

    @Test void identicalFunctionKeepsScoreAcrossMaterialsAndSuppliers() {
        var room = score("handcrafted:oak_", 0, 14, 1);
        assertEquals(room.total(), score("furniture:dark_cherry_", 2, 14, 1).total());
        assertEquals(room.total(), score("everycomp:hc/ash_", 1, 14, 1).total());
        assertTrue(room.total() > score("plain_", 0, 10, 1).total());
        assertTrue(room.total() > score("plain_", 0, 14, 0).total());
    }
}
