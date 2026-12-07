package com.cybersicilian.exile.rules.work.goal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.district.DistrictKind;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class GoalPickTest {
    static WorkGoal goal(String id, String handler, int priority, boolean leisure) {
        return new WorkGoal(id, handler, handler.equals("station") || handler.equals("visit") ? "trade" : "", Set.of(),
                priority, 0, 0, 0, WorkGoal.STUCK_TICKS, WorkGoal.RANGE, WorkGoal.Hours.DAYTIME, Map.of(), 0, 0, leisure,
                Optional.empty(), 0);
    }

    static GoalPick.Situation at(int time, long now, Map<String, Long> notBefore, Map<String, Long> stock) {
        return new GoalPick.Situation(time, now, notBefore, k -> stock.getOrDefault(k, 0L), id -> 0, new SplittableRandom(1));
    }

    @Test
    void districtBeforeStationBeforeLeisureWhateverThePriority() {
        List<WorkGoal> goals = List.of(goal("visit", "visit", 900, true), goal("craft", "station", 500, false),
                goal("fell", "fell", 10, false));
        List<String> order = GoalPick.order(goals, g -> true, at(1000, 0, Map.of(), Map.of())).stream().map(WorkGoal::id).toList();
        assertEquals(List.of("fell", "craft", "visit"), order);
    }

    @Test
    void priorityRanksGoalsOfOneStep() {
        List<WorkGoal> goals = List.of(goal("sow", "sow", 50, false), goal("fell", "fell", 125, false));
        assertEquals("fell", GoalPick.order(goals, g -> true, at(1000, 0, Map.of(), Map.of())).get(0).id());
    }

    @Test
    void nightWorkWaitsForDayAndHoursBound() {
        WorkGoal fell = goal("fell", "fell", 10, false);
        assertTrue(GoalPick.possible(fell, at(6000, 0, Map.of(), Map.of())));
        assertFalse(GoalPick.possible(fell, at(18000, 0, Map.of(), Map.of())), "daytime goals rest at night");
        WorkGoal.Hours morning = new WorkGoal.Hours(true, true, 0, 6000);
        assertTrue(morning.allows(5000));
        assertFalse(morning.allows(7000));
        assertTrue(new WorkGoal.Hours(false, true, -1, -1).allows(14000));
    }

    @Test
    void aGoalWaitsOutItsReoccurDelay() {
        WorkGoal visit = goal("visit", "visit", 10, true);
        Map<String, Long> notBefore = new HashMap<>();
        notBefore.put("visit", GoalPick.nextStart(new WorkGoal("visit", "visit", "town", Set.of(), 10, 0, 0, 1200, 200, 3,
                WorkGoal.Hours.DAYTIME, Map.of(), 0, 0, true, Optional.empty(), 40), 100));
        assertFalse(GoalPick.possible(visit, at(1000, 500, notBefore, Map.of())));
        assertTrue(GoalPick.possible(visit, at(1000, 1300, notBefore, Map.of())));
    }

    @Test
    void aFullTownStopsChoosingTheGoal() {
        WorkGoal fell = new WorkGoal("fell", "fell", "", Set.of(), 125, 10, 0, 0, 200, 3, WorkGoal.Hours.DAYTIME,
                Map.of("#minecraft:logs", 64), 0, 0, false, Optional.empty(), 0);
        assertTrue(GoalPick.possible(fell, at(1000, 0, Map.of(), Map.of("#minecraft:logs", 64L))));
        assertFalse(GoalPick.possible(fell, at(1000, 0, Map.of(), Map.of("#minecraft:logs", 65L))));
    }

    @Test
    void capsCountOthers() {
        WorkGoal capped = new WorkGoal("dig", "dig", "", Set.of(), 1, 0, 0, 0, 200, 3, WorkGoal.Hours.DAYTIME, Map.of(),
                2, 1, false, Optional.empty(), 0);
        assertTrue(GoalPick.room(capped, 1));
        assertFalse(GoalPick.room(capped, 2));
        GoalPick.Situation busy = new GoalPick.Situation(1000, 0, Map.of(), k -> 0, id -> 1, new SplittableRandom(1));
        assertFalse(GoalPick.possible(capped, busy), "one in town already on it");
    }

    @Test
    void tradesAndHandlersCheck() {
        WorkGoal cook = new WorkGoal("cook", "station", "cooking", Set.of("cook"), 80, 0, 0, 0, 200, 3,
                WorkGoal.Hours.DAYTIME, Map.of(), 0, 0, false, Optional.empty(), 0);
        assertTrue(cook.forTrade(Optional.of("cook")));
        assertFalse(cook.forTrade(Optional.of("smith")));
        assertFalse(cook.forTrade(Optional.empty()));
        assertTrue(cook.problems().isEmpty());
        assertEquals(Optional.of(DistrictKind.WOODLOT), goal("fell", "fell", 1, false).districtKind());
        assertFalse(goal("x", "juggle", 1, false).problems().isEmpty());
    }
}
