package com.cybersicilian.exile.rules.work.goal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.function.ToLongFunction;
import java.util.random.RandomGenerator;

/**
 * Chooses the next goal (#2508), after Millénaire's scheduler: of the goals that may run now, work beats leisure and
 * the higher priority (base plus a fresh random part) wins. Inside Exilecraft's one worker loop the order step comes
 * before priority (own district, then own station, then leisure; docs/station-work.md § The one worker loop), so
 * priority only ranks goals of the same step. Whether a goal can really start (a job in the district, a free station,
 * a tool) needs the world: the caller tries the returned goals in order and takes the first that starts.
 */
public final class GoalPick {
    private GoalPick() {}

    /**
     * What the world says about now.
     *
     * @param timeOfDay ticks into the day, for {@link WorkGoal.Hours}
     * @param now       game time
     * @param notBefore goal id to the game time before which it may not start (its reoccur delay, or a rest after
     *                  too many failures)
     * @param stock     the town's stock of an item id or {@code #tag}
     * @param inTown    how many others in the town are on a goal id now
     */
    public record Situation(int timeOfDay, long now, Map<String, Long> notBefore, ToLongFunction<String> stock,
                            ToIntFunction<String> inTown, RandomGenerator random) {}

    /** Whether {@code goal} may be chosen now, before asking the world whether it can start. */
    public static boolean possible(WorkGoal goal, Situation s) {
        if (!goal.hours().allows(s.timeOfDay())) return false;
        if (s.now() < s.notBefore().getOrDefault(goal.id(), Long.MIN_VALUE)) return false;
        for (Map.Entry<String, Integer> limit : goal.townLimits().entrySet()) {
            if (s.stock().applyAsLong(limit.getKey()) > limit.getValue()) return false;
        }
        return goal.maxInTown() <= 0 || s.inTown().applyAsInt(goal.id()) < goal.maxInTown();
    }

    /** The goals {@code eligible} lets through that may run now, best first. */
    public static List<WorkGoal> order(Collection<WorkGoal> goals, Predicate<WorkGoal> eligible, Situation s) {
        record Rolled(WorkGoal goal, int priority) {}
        List<Rolled> rolled = new ArrayList<>();
        for (WorkGoal g : goals) {
            if (!eligible.test(g) || !possible(g, s)) continue;
            int extra = g.priorityRandom() > 0 ? s.random().nextInt(g.priorityRandom() + 1) : 0;
            rolled.add(new Rolled(g, g.priority() + extra));
        }
        rolled.sort(Comparator.comparingInt((Rolled r) -> r.goal().leisure() ? 1 : 0)
                .thenComparingInt(r -> r.goal().step())
                .thenComparing(Comparator.comparingInt(Rolled::priority).reversed())
                .thenComparing(r -> r.goal().id()));
        return rolled.stream().map(Rolled::goal).toList();
    }

    /** Whether a place with {@code others} already on the goal has room for one more. */
    public static boolean room(WorkGoal goal, int others) {
        return goal.maxPerPlace() <= 0 || others < goal.maxPerPlace();
    }

    /** The game time before which a goal just started may not start again. */
    public static long nextStart(WorkGoal goal, long now) {
        return now + goal.reoccurTicks();
    }
}
