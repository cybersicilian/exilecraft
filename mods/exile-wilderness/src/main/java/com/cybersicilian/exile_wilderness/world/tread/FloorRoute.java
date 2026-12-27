package com.cybersicilian.exile_wilderness.world.tread;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Bounded, deterministic search over independently validated floor positions. */
public final class FloorRoute {
    private FloorRoute() {}

    public record Point(int x, int y, int z) {}
    public enum Cell { OPEN, BLOCKED, PENDING }
    public enum Status { FOUND, BLOCKED, PENDING, LIMIT }
    public record Result(Status status, List<Point> points) {
        public Result { points = List.copyOf(points); }
    }
    /** Must check support, headroom, water, structures and the complete transition; never load chunks. */
    @FunctionalInterface public interface Probe { Cell check(Point from, Point to); }

    public static Result find(Point start, Point goal, int limit, Probe probe) {
        return new Search(start, goal, limit, probe).step(Integer.MAX_VALUE).orElseThrow();
    }

    /** Work may be spread over ticks. A completed route must be revalidated before it is used. */
    public static final class Search {
        private static final int[][] DIRECTIONS = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
        private static final int[] HEIGHTS = {0, 1, -1};
        private final Point start, goal;
        private final int limit;
        private final Probe probe;
        private final Map<Point, Point> previous = new HashMap<>();
        private final ArrayDeque<Point> queue = new ArrayDeque<>();
        private boolean pending, limited;
        private Result result;

        public Search(Point start, Point goal, int limit, Probe probe) {
            if (limit < 1) throw new IllegalArgumentException("limit must be positive");
            this.start = start; this.goal = goal; this.limit = limit; this.probe = probe;
            Cell initial = probe.check(start, start);
            if (initial != Cell.OPEN) result = new Result(initial == Cell.PENDING ? Status.PENDING : Status.BLOCKED, List.of());
            else { previous.put(start, start); queue.add(start); }
        }

        /** At most {@code expansions} nodes are examined. Empty means more work remains. */
        public Optional<Result> step(int expansions) {
            if (expansions < 1) throw new IllegalArgumentException("expansions must be positive");
            if (result != null) return Optional.of(result);
            while (!queue.isEmpty() && expansions-- > 0) {
                Point at = queue.removeFirst();
                if (at.equals(goal)) {
                    List<Point> path = new ArrayList<>();
                    for (Point p = at; ; p = previous.get(p)) {
                        path.add(p);
                        if (p.equals(start)) break;
                    }
                    Collections.reverse(path);
                    result = new Result(Status.FOUND, path);
                    return Optional.of(result);
                }
                for (int[] d : DIRECTIONS) for (int dy : HEIGHTS) {
                    Point next = new Point(at.x + d[0], at.y + dy, at.z + d[1]);
                    if (previous.containsKey(next)) continue;
                    Cell cell = probe.check(at, next);
                    if (cell == Cell.PENDING) { pending = true; continue; }
                    if (cell != Cell.OPEN) continue;
                    if (previous.size() >= limit) { limited = true; continue; }
                    previous.put(next, at);
                    queue.addLast(next);
                }
            }
            if (queue.isEmpty()) result = new Result(limited ? Status.LIMIT : pending ? Status.PENDING : Status.BLOCKED, List.of());
            return Optional.ofNullable(result);
        }
    }
}
