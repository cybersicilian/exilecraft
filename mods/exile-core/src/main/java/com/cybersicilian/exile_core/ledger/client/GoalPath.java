package com.cybersicilian.exile_core.ledger.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Resolve one route through AND groups and OR choices. Only observed progress can complete a goal. */
final class GoalPath<K> {
    record Rule<K>(String name, List<K> targets, boolean any) {}
    record Step<K>(K id, int done, int total, String action) {}
    interface Graph<K> {
        boolean done(K id);
        boolean credited(K id, String name);
        List<List<Rule<K>>> groups(K id);
        K chapter(K id);
    }

    private final Graph<K> graph;
    private final List<Step<K>> path = new ArrayList<>();
    private final Set<K> visiting = new HashSet<>();

    private GoalPath(Graph<K> graph) { this.graph = graph; }

    static <K> List<Step<K>> to(Graph<K> graph, K goal) {
        GoalPath<K> plan = new GoalPath<>(graph);
        plan.visit(goal);
        return List.copyOf(plan.path);
    }

    private boolean met(K id, Rule<K> rule) {
        if (graph.credited(id, rule.name())) return true;
        if (rule.targets().isEmpty()) return false;
        return rule.any() ? rule.targets().stream().anyMatch(graph::done) : rule.targets().stream().allMatch(graph::done);
    }

    private boolean visit(K id) {
        if (graph.done(id) || !visiting.add(id)) return false;
        var groups = graph.groups(id);
        List<List<Rule<K>>> left = new ArrayList<>();
        for (var group : groups) if (group.stream().noneMatch(r -> met(id, r))) left.add(group);
        // Prefer a prerequisite before an action. A direct verb is preferable to a speculative detour.
        left.sort(java.util.Comparator.comparing(g -> !g.getFirst().name().startsWith("after")));
        String action = left.isEmpty() ? "" : left.getFirst().getFirst().name();
        int done = groups.size() - left.size(), total = groups.size();
        if (groups.size() == 1 && groups.getFirst().size() == 1) {
            var gate = groups.getFirst().getFirst();
            if (!gate.any() && gate.targets().size() > 1) {
                total = gate.targets().size();
                done = (int) gate.targets().stream().filter(graph::done).count();
            }
        }
        path.add(new Step<>(id, done, total, action));
        K chapter = graph.chapter(id);
        if (chapter != null && !chapter.equals(id) && visit(chapter)) return true;
        for (var group : left) {
            for (var rule : group) {
                if (rule.targets().isEmpty()) return true;
                for (K other : rule.targets()) if (visit(other)) return true;
            }
        }
        return true;
    }
}
