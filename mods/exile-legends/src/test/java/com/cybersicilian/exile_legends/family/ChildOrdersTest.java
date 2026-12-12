package com.cybersicilian.exile_legends.family;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** A player's grown children follow and stay (#3357): only for their parent, only once grown, in a fixed cycle. */
class ChildOrdersTest {
    final UUID player = UUID.randomUUID(), spouse = UUID.randomUUID(), child = UUID.randomUUID(), stranger = UUID.randomUUID();

    FamilyTree tree() {
        FamilyTree t = new FamilyTree();
        t.member(player, "Ash", true);
        t.member(spouse, "Bree", false);
        t.born(child, "Cole", List.of(player, spouse), 0);
        return t;
    }

    @Test
    void onlyAParentOrdersAGrownChild() {
        FamilyTree t = tree();
        assertEquals(Optional.empty(), ChildOrders.refuses(player, child, t, false));
        assertEquals(Optional.empty(), ChildOrders.refuses(spouse, child, t, false), "either parent");
        assertEquals(Optional.of("too_young"), ChildOrders.refuses(player, child, t, true));
        assertEquals(Optional.of("not_yours"), ChildOrders.refuses(stranger, child, t, false));
        assertEquals(Optional.of("not_yours"), ChildOrders.refuses(child, player, t, false), "a child doesn't order a parent");
    }

    @Test
    void sneakUseCyclesFollowStayFree() {
        ChildOrders.Mode m = ChildOrders.Mode.FREE;
        assertEquals(ChildOrders.Mode.FOLLOW, m = m.next());
        assertEquals(ChildOrders.Mode.STAY, m = m.next());
        assertEquals(ChildOrders.Mode.FREE, m.next());
        for (ChildOrders.Mode each : ChildOrders.Mode.values()) assertEquals(each, ChildOrders.Mode.of(each.key()));
        assertEquals(ChildOrders.Mode.FREE, ChildOrders.Mode.of("nonsense"));
    }

    @Test
    void aFollowerCatchesUpUnlessLost() {
        assertEquals(ChildOrders.Step.WAIT, ChildOrders.step(2, true));
        assertEquals(ChildOrders.Step.CATCH_UP, ChildOrders.step(10, true));
        assertEquals(ChildOrders.Step.LOST, ChildOrders.step(ChildOrders.FOLLOW_LOST + 1, true));
        assertTrue(ChildOrders.step(1, false) == ChildOrders.Step.LOST, "another world is lost too");
    }
}
