package com.cybersicilian.exile_core.ledger.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.ledger.client.GoalPath.Rule;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GoalPathTest implements GoalPath.Graph<String> {
    private final Set<String> earned = new HashSet<>(), credits = new HashSet<>();
    private final Map<String, List<List<Rule<String>>>> requirements = new HashMap<>();

    public boolean done(String id) { return earned.contains(id); }
    public boolean credited(String id, String name) { return credits.contains(id + "/" + name); }
    public String chapter(String id) { return id.equals("wheel") ? "gate" : null; }
    public List<List<Rule<String>>> groups(String id) { return requirements.getOrDefault(id, List.of()); }
    private static Rule<String> all(String name, String... ids) { return new Rule<>(name, List.of(ids), false); }
    private List<String> path(String id) { return GoalPath.to(this, id).stream().map(GoalPath.Step::id).toList(); }

    @Test void laterChapterFollowsItsRealGateAndThenTheRemainingGroups() {
        requirements.put("gate", List.of(List.of(all("c0", "start", "kiln", "boss"))));
        requirements.put("wheel", List.of(List.of(all("make")), List.of(all("after", "iron", "mill"))));
        earned.add("start");
        assertEquals(List.of("wheel", "gate", "kiln"), path("wheel"));
        var gate = GoalPath.to(this, "gate").getFirst();
        assertEquals(1, gate.done());
        assertEquals(3, gate.total());
        earned.add("kiln");
        assertEquals(List.of("wheel", "gate", "boss"), path("wheel"));
        earned.addAll(List.of("gate", "boss", "iron"));
        assertEquals(List.of("wheel", "mill"), path("wheel"));
        earned.add("mill");
        assertEquals("make", GoalPath.to(this, "wheel").getFirst().action());
        earned.add("wheel");
        assertTrue(path("wheel").isEmpty());
    }

    @Test void alternativesAndActualCriteriaWinOverTheFirstListedAction() {
        requirements.put("meal", List.of(List.of(new Rule<>("food", List.of("fish", "hunt"), true)),
                List.of(all("cook"), all("dry"))));
        earned.add("hunt");
        var next = GoalPath.to(this, "meal").getLast();
        assertEquals("cook", next.action());
        assertEquals(1, next.done());
        credits.add("meal/dry");
        assertEquals(2, GoalPath.to(this, "meal").getFirst().done());
    }

    @Test void cyclesCannotLoopOrPreventFollowingAnotherRoute() {
        requirements.put("a", List.of(List.of(new Rule<>("c0", List.of("a", "b"), true))));
        assertEquals(List.of("a", "b"), path("a"));
    }

    @Test void pinPromotesWithoutDuplicatesAndCompletionAdvancesInOrder() {
        var queue = new GoalQueue<String>();
        queue.add("kiln");
        queue.add("blade");
        queue.add("kiln");
        queue.pin("blade");
        queue.add("wheel");
        assertEquals(List.of("blade", "kiln", "wheel"), queue.list());
        queue.retire("blade"::equals);
        assertEquals("kiln", queue.first());
        queue.remove("kiln");
        assertEquals("wheel", queue.first());
        queue.clear();
        assertNull(queue.first());
    }
}
