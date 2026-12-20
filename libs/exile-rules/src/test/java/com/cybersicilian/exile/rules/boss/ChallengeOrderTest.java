package com.cybersicilian.exile.rules.boss;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** #731: the Queen's shown turn order visits every fighter, three blows each, and survives comings and goings. */
class ChallengeOrderTest {
    private static ChallengeOrder<String> of(String... names) {
        ChallengeOrder<String> o = new ChallengeOrder<>();
        o.sync(List.of(names));
        return o;
    }

    @Test
    void visitsEveryFighterThreeBlowsEach() {
        ChallengeOrder<String> o = of("ann", "bea", "cal");
        List<String> challenged = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            challenged.add(o.current());
            o.took();
        }
        assertEquals(List.of("ann", "ann", "ann", "bea", "bea", "bea", "cal", "cal", "cal"), challenged);
        assertEquals("ann", o.current(), "round again");
        assertEquals(List.of("ann", "bea", "cal"), o.upcoming());
    }

    @Test
    void theChallengedLeavingPassesToTheNext() {
        ChallengeOrder<String> o = of("ann", "bea", "cal");
        o.pass();
        o.took();
        assertEquals("bea", o.current());
        o.sync(List.of("ann", "cal"));
        assertEquals("cal", o.current());
        assertEquals(ChallengeOrder.TURNS_EACH, o.remaining(), "a fresh challenge");
        o.sync(List.of("ann"));
        assertEquals("ann", o.current());
    }

    @Test
    void othersComingAndGoingKeepTheChallenge() {
        ChallengeOrder<String> o = of("ann", "bea", "cal");
        o.pass();
        o.took();
        o.sync(List.of("bea", "cal", "dan"));
        assertEquals("bea", o.current());
        assertEquals(ChallengeOrder.TURNS_EACH - 1, o.remaining());
        assertEquals(List.of("bea", "cal", "dan"), o.upcoming(), "a newcomer joins at the end");
        assertEquals("cal", o.after(1));
    }

    @Test
    void departingLastFighterWrapsBeforeNewcomersJoin() {
        ChallengeOrder<String> o = of("ann", "bea", "cal");
        o.pass();
        o.pass();
        o.sync(List.of("ann", "bea", "dan"));
        assertEquals("ann", o.current());
        assertEquals(List.of("ann", "bea", "dan"), o.upcoming());
    }

    @Test
    void nobodyHere() {
        ChallengeOrder<String> o = of();
        assertNull(o.current());
        assertNull(o.took());
        assertEquals(0, o.remaining());
        o.sync(List.of("ann"));
        assertEquals("ann", o.current());
        o.took();
        o.took();
        assertEquals("ann", o.took(), "alone, she challenges the one fighter each time");
    }
}
