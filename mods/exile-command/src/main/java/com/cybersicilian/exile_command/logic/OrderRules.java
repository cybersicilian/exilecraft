package com.cybersicilian.exile_command.logic;

import java.util.ArrayList;
import java.util.List;

/** The order rules that need no Minecraft types: waypoint queues and patrol legs. */
public final class OrderRules {
    /** Attack-move and patrol take on foes this close to the unit (a defensive or aggressive unit). */
    public static final double ON_THE_WAY = 8;
    /** Waypoints a unit can have queued after its current one. */
    public static final int MAX_QUEUE = 16;

    private OrderRules() {
    }

    /** {@code queue} with {@code p} added at the end; a full queue drops the new point. */
    public static <T> List<T> append(List<T> queue, T p) {
        if (queue.size() >= MAX_QUEUE) return queue;
        List<T> out = new ArrayList<>(queue);
        out.add(p);
        return List.copyOf(out);
    }

    /** Arrived at the current waypoint: the next one, or null when the queue is spent. */
    public static <T> T next(List<T> queue) {
        return queue.isEmpty() ? null : queue.get(0);
    }

    /** The queue left once its head becomes the current waypoint. */
    public static <T> List<T> rest(List<T> queue) {
        return queue.isEmpty() ? queue : List.copyOf(queue.subList(1, queue.size()));
    }

    /** A patrol reached one end: it turns round, the end it came from becoming its goal. {goal, from}. */
    public static <T> List<T> turnRound(T goal, T from) {
        return List.of(from, goal);
    }

    /** The point a queued waypoint is measured from: the last queued one, else the current goal. */
    public static <T> T lastGoal(T current, List<T> queue) {
        return queue.isEmpty() ? current : queue.get(queue.size() - 1);
    }
}
