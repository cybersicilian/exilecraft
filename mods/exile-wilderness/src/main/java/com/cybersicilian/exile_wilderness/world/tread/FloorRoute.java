package com.cybersicilian.exile_wilderness.world.tread;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

    /** The caller bounds the search by supplying BLOCKED outside its corridor. */
    public static Result find(Point start, Point goal, int limit, Probe probe) {
        if (limit < 1) throw new IllegalArgumentException("limit must be positive");
        Cell initial = probe.check(start, start);
        if (initial == Cell.PENDING) return new Result(Status.PENDING, List.of());
        if (initial == Cell.BLOCKED) return new Result(Status.BLOCKED, List.of());
        Map<Point, Point> previous = new HashMap<>();
        ArrayDeque<Point> queue = new ArrayDeque<>();
        previous.put(start, start);
        queue.add(start);
        boolean pending = false;
        boolean limited = false;
        int[][] directions = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
        while (!queue.isEmpty()) {
            Point at = queue.removeFirst();
            if (at.equals(goal)) {
                List<Point> path = new ArrayList<>();
                for (Point p = at; ; p = previous.get(p)) {
                    path.add(p);
                    if (p.equals(start)) break;
                }
                Collections.reverse(path);
                return new Result(Status.FOUND, path);
            }
            for (int[] d : directions) {
                for (int dy : new int[] {0, 1, -1}) {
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
        }
        return new Result(limited ? Status.LIMIT : pending ? Status.PENDING : Status.BLOCKED, List.of());
    }
}
