package com.cybersicilian.exile.rules.annals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The History skill's rules: the timeline, what a place tells, and what sort a Chronicle kind is. */
class AnnalsTest {
    @Test
    void theTimelineHoldsEveryYearOnce() {
        List<Timeline.Year> years = List.of(new Timeline.Year(-299, 1, 0, 3), new Timeline.Year(1, 2, 1, 5), new Timeline.Year(62, 0, 1, 1));
        Timeline t = Timeline.cut(years, -299, 62, 100);
        assertTrue(t.bins().size() <= 100);
        assertEquals(-299, t.bins().getFirst().from());
        assertEquals(62, t.bins().getLast().to());
        for (int i = 1; i < t.bins().size(); i++) assertEquals(t.bins().get(i - 1).to() + 1, t.bins().get(i).from());
        assertEquals(3, t.bins().stream().mapToInt(Timeline.Bin::known).sum());
        assertEquals(9, t.bins().stream().mapToInt(Timeline.Bin::total).sum());
        assertEquals(4, t.bins().stream().mapToInt(Timeline.Bin::blank).sum());
        assertEquals(1, Timeline.cut(List.of(), 61, 61, 100).bins().size(), "a world a year old is one stretch");
    }

    @Test
    void theLevelTurnsGlimpsesIntoKnowledge() {
        assertEquals(Recall.State.GLIMPSED, Recall.onGround(1, true));
        assertEquals(Recall.State.KNOWN, Recall.onGround(Recall.MAJOR_AT, true));
        assertEquals(Recall.State.GLIMPSED, Recall.onGround(Recall.MAJOR_AT, false));
        assertEquals(Recall.State.KNOWN, Recall.onGround(Recall.ANY_AT, false));
        assertEquals(24, Recall.reach(0, false));
        assertEquals(96, Recall.reach(1, true));
        assertEquals(4, Recall.linesADay(1, false));
        assertEquals(26, Recall.linesADay(99, true));
    }

    @Test
    void aKindTellsItsSort() {
        assertEquals(EventSort.BATTLE, EventSort.of("raid_leader_slain"));
        assertEquals(EventSort.BATTLE, EventSort.of("boss_fell"));
        assertEquals(EventSort.DEATH, EventSort.of("townsperson_died"));
        assertEquals(EventSort.FOUNDING, EventSort.of("record_tower_raised"));
        assertEquals(EventSort.PEOPLES, EventSort.of("faction_hostile"));
        assertEquals(EventSort.DISASTER, EventSort.of("disaster_flood"));
        assertEquals(EventSort.MAKING, EventSort.of("calling_relic"));
        assertEquals(EventSort.LIFE, EventSort.of("townsfolk_couple"));
    }
}
