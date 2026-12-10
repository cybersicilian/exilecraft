package com.cybersicilian.exile.rules.realm;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.realm.calc.Arms;
import com.cybersicilian.exile.rules.realm.trade.TollPost;
import com.cybersicilian.exile.rules.realm.trade.TollPost.Line;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Toll posts on the roads (#1914): what a load owes, where the post stands, which way a traveller passes, going round
 * it (#1939); and arms.
 */
class TollPostTest {
    @Test
    void aLoadPaysItsShareRoundedUpSoAnyTolledPackPays() {
        assertEquals(12, TollPost.due(List.of(new Line(10, 10)), 120), "12% of 100 copper");
        assertEquals(1, TollPost.due(List.of(new Line(1, 2)), 2), "a cheap staple still pays a copper");
        assertEquals(0, TollPost.due(List.of(new Line(40, 5)), 0), "a free road takes nothing");
        assertEquals(0, TollPost.due(List.of(), 250), "an empty pack owes nothing");
        assertEquals(30 * 7 * 250 + 3 * 100 * 250, TollPost.dueMilli(List.of(new Line(30, 7), new Line(3, 100)), 250));
        assertThrows(IllegalArgumentException.class, () -> TollPost.due(List.of(), 1001));
        assertThrows(IllegalArgumentException.class, () -> new Line(-1, 3));
    }

    @Test
    void aRoadCrossesWhereTheNextRealmBegins() {
        assertEquals(3, TollPost.crossing(Arrays.asList("a", "a", "a", "b", "b", "b")));
        assertEquals(-1, TollPost.crossing(Arrays.asList("a", "a", "a")), "one realm all the way: no post");
        assertEquals(-1, TollPost.crossing(Arrays.asList(null, null, null)), "no realm holds the road");
        assertEquals(-1, TollPost.crossing(Arrays.asList("a", null, null, "a")), "open land inside one realm");
        assertEquals(4, TollPost.crossing(Arrays.asList("a", "a", null, null, "b", "b")),
                "over open land, the post stands where the second realm begins");
        assertEquals(-1, TollPost.crossing(Arrays.asList(null, null, "b", "b")),
                "from open land into a realm is free (TradeLaw: unclaimed), so no post");
    }

    @Test
    void ofSeveralCrossingsTheOneNearestTheMiddle() {
        List<String> road = new ArrayList<>();
        for (int i = 0; i < 20; i++) road.add(i < 3 ? "a" : i < 11 ? "b" : "c");
        assertEquals(11, TollPost.crossing(road));
        road.set(19, "a");
        assertEquals(11, TollPost.crossing(road));
    }

    @Test
    void aRoadRunsAlongTheAxisItIsNearest() {
        assertArrayEquals(new int[] {1, 0}, TollPost.axis(6, 2));
        assertArrayEquals(new int[] {-1, 0}, TollPost.axis(-6, -6));
        assertArrayEquals(new int[] {0, 1}, TollPost.axis(1, 5));
        assertArrayEquals(new int[] {0, -1}, TollPost.axis(-2, -5));
        assertArrayEquals(new int[] {1, 0}, TollPost.axis(0, 0));
    }

    @Test
    void whichWayATravellerPassesAndWhetherTheyStandAtTheBoom() {
        assertEquals(1, TollPost.heading(-1.2, 0.4, 1, 0), "behind the boom on an east road: going east");
        assertEquals(-1, TollPost.heading(1.2, 0.4, 1, 0));
        assertEquals(1, TollPost.heading(0.3, 1.0, 0, -1), "on a north road, south of the boom goes north");
        assertEquals(0, TollPost.heading(0, 2, 1, 0));
        assertTrue(TollPost.atBoom(-1.5, 2.4, 1, 0));
        assertFalse(TollPost.atBoom(-2.0, 0, 1, 0), "too far along the road");
        assertFalse(TollPost.atBoom(-1.0, 3.1, 1, 0), "beside the boom's end: going round");
        assertTrue(TollPost.atBoom(2.4, 1.0, 0, 1));
    }

    @Test
    void goingRoundIsCrossingTheBoomsLineNearThePost() {
        assertEquals(0, TollPost.crossed(-2.0, 1.5), "behind to ahead: went ahead");
        assertEquals(1, TollPost.crossed(3.0, -0.5), "ahead to behind: went back");
        assertEquals(-1, TollPost.crossed(-3.0, -1.0), "still behind");
        assertEquals(-1, TollPost.crossed(-1.0, 0.0), "level with the boom is not across yet");
        assertEquals(-1, TollPost.crossed(-10.0, 10.0), "twenty blocks at once is a teleport, not a walk");
        assertTrue(TollPost.watched(4.0, 40.0, 1, 0), "forty blocks off the road, still in the post's sight");
        assertFalse(TollPost.watched(4.0, 60.0, 1, 0), "too far off the road: crossing the border elsewhere");
        assertFalse(TollPost.watched(20.0, 3.0, 1, 0), "too far along the road");
        assertTrue(TollPost.watched(3.0, 15.0, 0, 1));
    }

    @Test
    void aDodgedTollWeighsWhatItOwedAndAShutRoadMore() {
        List<Line> load = List.of(new Line(10, 10));
        assertEquals(12, TollPost.dodged(load, 120, false), "the toll it owed");
        assertEquals(0, TollPost.dodged(List.of(), 120, false), "empty-handed, nothing owed");
        assertEquals(0, TollPost.dodged(load, 0, false), "a free way owes nothing");
        assertEquals(50, TollPost.dodged(load, 0, true), "a shut road: half the load's worth");
        assertEquals(60, TollPost.dodged(load, 600, true), "a shut road never weighs less than its toll");
        assertEquals(0, TollPost.dodged(List.of(), 0, true), "empty-handed on a shut road is no smuggling");
    }

    @Test
    void armsKeepTheRuleOfTinctureAndComeFromTheirSeed() {
        Set<Arms> seen = new HashSet<>();
        for (long seed = 0; seed < 400; seed++) {
            Arms a = Arms.of(seed);
            assertEquals(a, Arms.of(seed), "the same seed, the same arms");
            assertNotEquals(Arms.metal(a.field()), Arms.metal(a.charge()), "a metal on a colour or a colour on a metal");
            seen.add(a);
        }
        assertTrue(seen.size() > 60, "houses are told apart: " + seen.size());
    }

    @Test
    void chargesLieInsideTheField() {
        for (Arms.Division d : Arms.Division.values()) {
            Arms a = new Arms(0, 14, d);
            for (double[] r : a.charges(12, 9)) {
                assertTrue(r[0] >= 0 && r[1] >= 0 && r[2] <= 12 && r[3] <= 9 && r[2] > r[0] && r[3] > r[1], d.name());
            }
        }
        assertThrows(IllegalArgumentException.class, () -> new Arms(3, 3, Arms.Division.FESS));
    }
}
