package com.cybersicilian.exile.rules.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.work.Wages;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SquadsTest {
    private static List<UUID> ids(int n) {
        List<UUID> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(new UUID(0, i));
        return out;
    }

    @Test
    void ctrlAndADigitMakesASquadWithADefaultName() {
        Squads s = new Squads();
        List<UUID> u = ids(3);
        Squads.Squad made = s.assign(2, u, x -> true).orElseThrow();
        assertEquals("Squad 2", made.name());
        assertEquals(u, made.members());
        assertTrue(s.assign(0, u, x -> true).isEmpty(), "only 1 to 9");
        assertTrue(s.assign(5, List.of(), x -> true).isEmpty(), "nothing selected makes nothing");
    }

    @Test
    void refillingKeepsMembersOutOfSightAndDropsSeenOnesLeftOut() {
        Squads s = new Squads();
        List<UUID> u = ids(4);
        s.assign(1, u, x -> true);
        s.rename(1, "Vanguard");
        Set<UUID> seen = Set.of(u.get(0), u.get(1));
        UUID fresh = new UUID(1, 1);
        Squads.Squad refilled = s.assign(1, List.of(u.get(0), fresh), seen::contains).orElseThrow();
        assertEquals(List.of(u.get(2), u.get(3), u.get(0), fresh), refilled.members(),
                "unseen members stay; seen u1 was left out of the selection, so it leaves");
        assertEquals("Vanguard", refilled.name(), "a refill keeps the name");
    }

    @Test
    void aUnitIsInOneSquadAtATime() {
        Squads s = new Squads();
        List<UUID> u = ids(3);
        s.assign(1, u, x -> true);
        s.assign(2, List.of(u.get(1)), x -> true);
        assertEquals(List.of(u.get(0), u.get(2)), s.get(1).orElseThrow().members());
        assertEquals(2, s.of(u.get(1)).orElseThrow().number());
    }

    @Test
    void splitSendsEverySecondMemberToTheFirstFreeNumber() {
        Squads s = new Squads();
        List<UUID> u = ids(5);
        s.assign(1, u, x -> true);
        s.rename(1, "Vanguard");
        s.supply(1, OptionalLong.of(42L));
        s.assign(2, List.of(new UUID(9, 9)), x -> true);
        Squads.Squad out = s.split(1).orElseThrow();
        assertEquals(3, out.number(), "1 and 2 are taken");
        assertEquals(List.of(u.get(1), u.get(3)), out.members());
        assertEquals(List.of(u.get(0), u.get(2), u.get(4)), s.get(1).orElseThrow().members());
        assertEquals("Vanguard 3", out.name());
        assertEquals(OptionalLong.of(42L), out.supply(), "the split draws on the same crate");
    }

    @Test
    void splitNeedsTwoMembersAndAFreeNumber() {
        Squads s = new Squads();
        s.assign(1, ids(1), x -> true);
        assertTrue(s.split(1).isEmpty(), "one member can't split");
        for (int n = 1; n <= 9; n++) s.assign(n, List.of(new UUID(n, 0), new UUID(n, 1)), x -> true);
        assertTrue(s.split(4).isEmpty(), "all nine numbers taken");
        assertTrue(s.split(7).isEmpty());
    }

    @Test
    void mergeJoinsMembersAndKeepsTheTargetsNameAndCrate() {
        Squads s = new Squads();
        List<UUID> u = ids(4);
        s.assign(1, u.subList(0, 2), x -> true);
        s.assign(2, u.subList(2, 4), x -> true);
        s.rename(2, "Wall");
        s.supply(1, OptionalLong.of(7L));
        assertTrue(s.merge(1, 2));
        assertTrue(s.get(1).isEmpty(), "the merged squad is gone");
        Squads.Squad wall = s.get(2).orElseThrow();
        assertEquals(List.of(u.get(2), u.get(3), u.get(0), u.get(1)), wall.members());
        assertEquals("Wall", wall.name());
        assertEquals(OptionalLong.of(7L), wall.supply(), "a squad with no crate takes the other's");
        assertFalse(s.merge(2, 2));
        assertFalse(s.merge(5, 2));
    }

    @Test
    void disbandRenameAndLeave() {
        Squads s = new Squads();
        List<UUID> u = ids(2);
        s.assign(3, u, x -> true);
        assertTrue(s.rename(3, "   "));
        assertEquals("Squad 3", s.get(3).orElseThrow().name(), "a blank name is the default");
        assertTrue(s.rename(3, "A very long name that runs on and on"));
        assertEquals(Squads.MAX_NAME, s.get(3).orElseThrow().name().length());
        assertTrue(s.leave(u.get(0)));
        assertFalse(s.leave(u.get(0)));
        assertTrue(s.leave(u.get(1)));
        assertTrue(s.get(3).isPresent(), "an emptied squad keeps its name and crate until disbanded");
        assertTrue(s.disband(3).isPresent());
        assertTrue(s.isEmpty());
    }

    @Test
    void restoreRebuildsSavedSquads() {
        Squads saved = new Squads();
        saved.assign(1, ids(3), x -> true);
        saved.supply(1, OptionalLong.of(-5L));
        Squads loaded = new Squads();
        saved.all().forEach(loaded::restore);
        assertEquals(saved.all(), loaded.all());
        assertEquals(Set.copyOf(ids(3)), loaded.members());
    }

    @Test
    void upkeepCountsEachMissOnceAndLeavesOnTheThird() {
        SquadUpkeep u = SquadUpkeep.joined(10);
        assertTrue(u.due(10));
        SquadUpkeep.Settled day = u.settle(10, true, true);
        assertFalse(day.leaves());
        assertFalse(day.upkeep().due(10), "fed and paid for today");
        assertEquals(SquadUpkeep.Status.OK, day.upkeep().status(10));
        SquadUpkeep.Settled d11 = day.upkeep().settle(11, false, true);
        assertTrue(d11.newlyUnfed());
        assertEquals(SquadUpkeep.Status.UNFED, d11.upkeep().status(11));
        SquadUpkeep.Settled again = d11.upkeep().settle(11, false, true);
        assertFalse(again.newlyUnfed(), "a miss counts once a day");
        SquadUpkeep.Settled d12 = again.upkeep().settle(12, false, true);
        assertFalse(d12.leaves());
        SquadUpkeep.Settled d13 = d12.upkeep().settle(13, false, true);
        assertTrue(d13.leaves(), "third unfed day in a row");
    }

    @Test
    void eatingLateInTheDayClearsTheStreakAndUnpaidShowsAfterUnfed() {
        SquadUpkeep u = SquadUpkeep.joined(1).settle(1, false, false).upkeep();
        assertEquals(SquadUpkeep.Status.UNFED, u.status(1), "unfed shows before unpaid");
        SquadUpkeep late = u.settle(1, true, false).upkeep();
        assertEquals(0, late.food().unpaidStreak());
        assertEquals(SquadUpkeep.Status.UNPAID, late.status(1));
        assertEquals(SquadUpkeep.Status.OK, late.status(2), "a new day hasn't been missed yet");
    }

    @Test
    void aSoldiersWageIsTheirTradesAtTheSoldiersRate() {
        assertEquals(15, Wages.soldier(10, 1.5));
        assertEquals(10, Wages.soldier(10, 1.0));
        assertEquals(Wages.MIN, Wages.soldier(10, 0), "nobody soldiers for nothing");
        assertEquals(Wages.MIN, Wages.soldier(0, -2));
    }
}
