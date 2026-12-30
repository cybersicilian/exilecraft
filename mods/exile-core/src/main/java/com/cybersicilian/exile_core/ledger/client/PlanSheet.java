package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile.rules.recipes.Plan;
import com.cybersicilian.exile_core.recipes.Jotter;
import com.cybersicilian.exile_core.recipes.Known;
import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.Thing;
import com.cybersicilian.exile_core.recipes.Things;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;

/**
 * The Plan worked out: the goals jotted down ({@link Jotter#goals}), each made the way chosen for it or the only way
 * there is, against what is carried and stored near. Read by the Plan page and by the shopping list pinned to the
 * screen ({@link PinnedList}); each keeps its own, worked out again only when the goals, the recipes read or the store
 * change. Client side.
 */
final class PlanSheet {
    /** One row of the Plan: a thing at its depth, and whether it is a goal itself. */
    record Row(Plan.Line line, int depth, boolean goal) {}

    private Plan.Result plan;
    private boolean automatic;

    private static boolean automatic() {
        var view = LedgerClient.latest;
        var skill = view == null ? null : view.skill(com.cybersicilian.exile.rules.Skill.ENGINEERING);
        return skill != null && skill.perks().stream().anyMatch(line -> line.taken()
                && line.id().equals(com.cybersicilian.exile_core.skills.EngineeringWavePerks.FACTORY_MIND));
    }
    private List<Row> written = List.of();
    private int edition = -1, pagesRead = -1;
    private Map<String, Long> store = Map.of();
    /** Each thing named on the Plan, and the ways found for it. */
    private final Map<String, Thing> named = new HashMap<>();
    private final Map<String, Plan.Way> ways = new HashMap<>();
    private final Map<String, Leaf> leaves = new HashMap<>();

    /** Works the Plan out against {@code have}, unless nothing it rests on has changed. */
    void work(Map<String, Long> have) {
        if (plan != null && !stale() && have.equals(store)) return;
        if (stale() || automatic) {
            named.clear();
            ways.clear();
            leaves.clear();
        }
        edition = Jotter.edition();
        pagesRead = RecipeBook.edition();
        automatic = automatic();
        store = have;
        List<Plan.Goal> goals = new ArrayList<>();
        for (Jotter.Goal g : Jotter.goals()) {
            named.put(g.thing().key(), g.thing().times(1));
            goals.add(new Plan.Goal(g.thing().key(), g.amount()));
        }
        plan = Plan.work(goals, this::way, have);
        List<Row> out = new ArrayList<>();
        plan.goals().forEach(l -> flatten(out, l, 0));
        written = out;
    }

    boolean stale() {
        return automatic != automatic() || pagesRead != RecipeBook.edition() || edition != Jotter.edition();
    }

    Plan.Result plan() { return plan; }

    List<Row> rows() { return written; }

    /** A thing named on the Plan, by key; null when it is not. */
    @Nullable
    Thing named(String key) { return named.get(key); }

    boolean names(String key) { return named.containsKey(key); }

    /** The recipe a way was read from, by the way's id. */
    @Nullable
    Leaf leaf(String wayId) { return leaves.get(wayId); }

    /** The things still to gather, each as many as are lacking, in the Plan's order. */
    List<Thing> lacking() {
        if (plan == null) return List.of();
        return plan.gather().entrySet().stream().filter(e -> named.containsKey(e.getKey())).map(e -> named.get(e.getKey()).times(e.getValue())).toList();
    }

    private static void flatten(List<Row> to, Plan.Line line, int depth) {
        to.add(new Row(line, depth, depth == 0));
        line.under().forEach(l -> flatten(to, l, depth + 1));
    }

    /** The way chosen for a thing, or the only one there is. */
    private Plan.Way way(String key) {
        if (ways.containsKey(key)) return ways.get(key);
        Thing t = named.get(key);
        Leaf leaf = null;
        Jotter.Way chosen = Jotter.way(key);
        if (t != null && chosen != null) leaf = RecipeBook.find(t, chosen.kind(), chosen.id());
        if (t != null && leaf == null && chosen == null) {
            List<Leaf> all = RecipeBook.ways(t);
            if (all.size() == 1) leaf = all.get(0);
            else if (automatic) {
                Plan.Way best = null;
                long cost = Long.MAX_VALUE;
                for (Leaf candidate : all) {
                    Plan.Way route = way(candidate);
                    if (route == null) continue;
                    long missing = Plan.shortfall(key, route, store);
                    if (missing < cost) {
                        best = route;
                        cost = missing;
                        if (cost == 0) break;
                    }
                }
                ways.put(key, best);
                return best;
            }
        }
        Plan.Way way = leaf == null ? null : way(leaf);
        ways.put(key, way);
        return way;
    }

    @Nullable
    private Plan.Way way(Leaf leaf) {
        String id = leaf.kind().id() + " " + leaf.id();
        List<Plan.Part> in = new ArrayList<>();
        for (Things i : leaf.inputs()) {
            if (i.isEmpty()) continue;
            List<Thing> options = i.options().stream().filter(Known::visible).toList();
            if (options.isEmpty()) return null;
            options.forEach(this::name);
            in.add(new Plan.Part(options.stream().map(Thing::key).toList(), i.amount()));
        }
        Map<String, Long> out = new LinkedHashMap<>();
        for (Things o : leaf.outputs()) {
            Thing product = o.options().stream().filter(Known::visible).findFirst().orElse(null);
            if (product == null) continue;
            name(product);
            out.merge(product.key(), o.amount(), Long::sum);
        }
        if (out.isEmpty()) return null;
        leaves.put(id, leaf);
        return new Plan.Way(id, in, out);
    }

    private void name(Thing t) { named.putIfAbsent(t.key(), t.times(1)); }
}
