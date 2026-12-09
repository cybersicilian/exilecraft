package com.cybersicilian.exile.rules.work;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.work.Escort.State;
import com.cybersicilian.exile.rules.work.Escort.Walk;
import org.junit.jupiter.api.Test;

class EscortTest {
    @Test
    void theGuideLeadsAndWaitsForYouToCatchUp() {
        Walk w = Escort.step(Walk.start(100), 98, 3);
        assertEquals(State.LEAD, w.state());
        w = Escort.step(w, 96, Escort.WAIT_AT + 1);
        assertEquals(State.WAIT, w.state(), "fell behind: the guide waits");
        w = Escort.step(w, 96, Escort.RESUME + 2);
        assertEquals(State.WAIT, w.state(), "still too far: still waiting");
        w = Escort.step(w, 96, Escort.RESUME);
        assertEquals(State.LEAD, w.state(), "caught up: on again");
    }

    @Test
    void atTheWayTheyStopThenWalkHome() {
        Walk w = Escort.step(Walk.start(10), Escort.THERE_AT, 2);
        assertEquals(State.THERE, w.state());
        assertEquals(State.LEAD, Escort.step(Walk.start(10), Escort.THERE_AT, Escort.WITH + 1).state(),
                "the guide is there but you are not: no arrival yet");
        for (int i = 0; i < Escort.PAUSE - 1; i++) w = Escort.step(w, 1, 2);
        assertEquals(State.THERE, w.state(), "the pause is not over");
        w = Escort.step(w, 1, 2);
        assertEquals(State.HOME, w.state());
        assertFalse(w.state().walking());
        assertEquals(w, Escort.step(w, 1, 2), "home is the end");
    }

    @Test
    void noHeadwayMeansNoWayThrough() {
        Walk w = Walk.start(50);
        for (int i = 0; i < Escort.STUCK_FOR - 1; i++) w = Escort.step(w, 50, 2);
        assertEquals(State.LEAD, w.state());
        assertEquals(State.STOPPED, Escort.step(w, 50, 2).state());
        Walk slow = Walk.start(50);
        double d = 50;
        for (int i = 0; i < Escort.STUCK_FOR * 3; i++) slow = Escort.step(slow, d -= 0.6, 2);
        assertEquals(State.LEAD, slow.state(), "a slow walk still makes headway");
    }

    @Test
    void leftAloneTheyGiveUp() {
        Walk w = Walk.start(100);
        for (int i = 0; i < Escort.LOST_FOR - 1; i++) w = Escort.step(w, 100, Double.POSITIVE_INFINITY);
        assertEquals(State.WAIT, w.state());
        w = Escort.step(w, 100, Double.POSITIVE_INFINITY);
        assertEquals(State.HOME, w.state());
        Walk back = Walk.start(100);
        for (int i = 0; i < Escort.LOST_FOR - 1; i++) back = Escort.step(back, 100, Escort.LOST + 1);
        back = Escort.step(back, 100, 3);
        assertEquals(0, back.away(), "coming back resets the count");
    }
}
