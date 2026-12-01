package com.cybersicilian.exile_command.logic;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class RtsLogicTest {
    @Test
    void recallingTwiceQuicklyTurnsTheView() {
        DoubleTap g = new DoubleTap();
        assertFalse(g.recall(3, 1000));
        assertTrue(g.recall(3, 1000 + DoubleTap.WINDOW_MS));
        assertFalse(g.recall(4, 1100), "another squad is a fresh recall");
        assertFalse(g.recall(4, 1100 + DoubleTap.WINDOW_MS + 1), "too slow");
    }

    @Test
    void waypointsQueueInOrderAndRunOut() {
        List<String> q = List.of();
        q = OrderRules.append(q, "b");
        q = OrderRules.append(q, "c");
        assertEquals("c", OrderRules.lastGoal("a", q));
        assertEquals("a", OrderRules.lastGoal("a", List.of()));
        assertEquals("b", OrderRules.next(q));
        q = OrderRules.rest(q);
        assertEquals("c", OrderRules.next(q));
        q = OrderRules.rest(q);
        assertNull(OrderRules.next(q), "the queue is spent: hold");
        for (int i = 0; i < 40; i++) q = OrderRules.append(q, "x" + i);
        assertEquals(OrderRules.MAX_QUEUE, q.size(), "a full queue takes no more");
    }

    @Test
    void patrolsTurnRound() {
        assertEquals(List.of("home", "gate"), OrderRules.turnRound("gate", "home"));
    }

    @Test
    void stancesSetHowFarAUnitFights() {
        assertFalse(Stance.PASSIVE.fights());
        assertEquals(0, Stance.PASSIVE.engageOnTheMove());
        assertEquals(OrderRules.ON_THE_WAY, Stance.DEFENSIVE.engageOnTheMove(), "defensive still clears its way");
        assertTrue(Stance.AGGRESSIVE.engage() > Stance.DEFENSIVE.engage());
        assertTrue(Stance.AGGRESSIVE.leash() > Stance.AGGRESSIVE.engage());
        assertEquals(Stance.DEFENSIVE, Stance.AGGRESSIVE.next());
        assertEquals(Stance.AGGRESSIVE, Stance.PASSIVE.next(), "the cycle wraps");
        assertEquals(Stance.PASSIVE, Stance.byId("passive"));
        assertEquals(Stance.DEFENSIVE, Stance.byId("nonsense"), "an unknown stance reads as the old HOLD");
    }
}
