package com.cybersicilian.exile.rules;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Finds the room on one side of a door by flood fill (design bible: room scanner). A room is enclosed when the
 * fill stays under the volume limit; open space that escapes the limit means "outdoors".
 */
public final class RoomScan {
    public static final int DEFAULT_MAX_VOLUME = 4096;

    /**
     * @param windowCells the glass in the walls
     * @param walls       wall blocks around the room, floor and ceiling included
     * @param unworked    how many of them are bare ground ({@link BlockGrid#unworked})
     */
    public record Room(boolean enclosed, Set<Pos> interior, List<Pos> doors, List<Pos> windowCells, int lights,
                       List<Placed> furniture, int floorArea, int walls, int unworked) {
        public int volume() { return interior.size(); }

        public int windows() { return windowCells.size(); }

        /**
         * Doors into the room, each once whatever its height: a door cell counts only when the cell below it is not a
         * door too, so a two-high door is one door (a stacked column of door cells is one opening).
         */
        public int doorCount() {
            Set<Pos> cells = new HashSet<>(doors);
            int n = 0;
            for (Pos d : cells) if (!cells.contains(d.offset(0, -1, 0))) n++;
            return n;
        }
    }

    public record Placed(Pos pos, FurnitureSpec spec) {}

    /** Every floor in the room, one over another: a column counts once for each place in it to stand, and at least once. */
    private static int floorArea(Set<Pos> interior) {
        Map<Long, Integer> standing = new HashMap<>();
        for (Pos p : interior) {
            boolean floor = !interior.contains(p.offset(0, -1, 0)) && interior.contains(p.offset(0, 1, 0));
            standing.merge(((long) p.x() << 32) ^ (p.z() & 0xffffffffL), floor ? 1 : 0, Integer::sum);
        }
        return standing.values().stream().mapToInt(n -> Math.max(1, n)).sum();
    }

    private static final int[][] DIRS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private RoomScan() {}

    /** Fills from {@code start} (an open position, usually just inside a door). */
    public static Room scan(BlockGrid grid, Pos start, int maxVolume) { return scan(grid, start, maxVolume, p -> true); }

    /**
     * As {@link #scan(BlockGrid, Pos, int)}, but the fill stays {@code within} a bound: an open cell outside it is an
     * opening into the room, listed with its doors, and the fill goes no further. The bound is the sky for "which room
     * am I in" (an arch, a doorway with no door, an empty window), where a room needn't be sealed to be one.
     */
    public static Room scan(BlockGrid level, Pos start, int maxVolume, Predicate<Pos> within) {
        BlockGrid grid = new Once(level);
        Set<Pos> seen = new HashSet<>();
        Set<Pos> doors = new HashSet<>();
        Set<Pos> windows = new HashSet<>();
        Set<Pos> lights = new HashSet<>();
        Set<Pos> scoredWalls = new HashSet<>();
        int unworked = 0;
        List<Placed> furniture = new ArrayList<>();
        ArrayDeque<Pos> queue = new ArrayDeque<>();
        if (grid.kind(start.x(), start.y(), start.z()) != BlockGrid.Kind.OPEN || !within.test(start)) {
            return new Room(false, Set.of(), List.of(), List.of(), 0, List.of(), 0, 0, 0);
        }
        queue.add(start);
        seen.add(start);
        while (!queue.isEmpty()) {
            if (seen.size() > maxVolume) {
                return new Room(false, seen, new ArrayList<>(doors), new ArrayList<>(windows), lights.size(), furniture, 0,
                        scoredWalls.size(), unworked);
            }
            Pos p = queue.poll();
            FurnitureSpec f = grid.furniture(p.x(), p.y(), p.z());
            if (f != null) furniture.add(new Placed(p, f));
            for (int[] d : DIRS) {
                Pos n = p.offset(d[0], d[1], d[2]);
                if (seen.contains(n)) continue;
                BlockGrid.Kind kind = grid.kind(n.x(), n.y(), n.z());
                if ((kind == BlockGrid.Kind.OPEN || kind == BlockGrid.Kind.LIGHT) && !within.test(n)) {
                    doors.add(n);   // an opening: the fill's bound, not more room
                    continue;
                }
                if (d[1] != 0 && (kind == BlockGrid.Kind.OPEN || kind == BlockGrid.Kind.LIGHT) && floorHole(grid, p, n)) {
                    doors.add(n);   // a ladder hole or stairwell: the next storey is a room of its own (Ian, 2026-12-11)
                    continue;
                }
                switch (kind) {
                    case OPEN -> { seen.add(n); queue.add(n); }
                    case DOOR -> doors.add(n);
                    case WINDOW -> {
                        // What the glass is counts for the room's looks, skylights too (Ian, 2026-12-17).
                        FurnitureSpec pane = windows.add(n) ? grid.furniture(n.x(), n.y(), n.z()) : null;
                        if (pane != null) furniture.add(new Placed(n, pane));
                    }
                    case LIGHT -> { lights.add(n); seen.add(n); queue.add(n); }
                    case WALL -> {
                        // A shell piece counts as furniture only beside the room, not over or under it: a stair roof
                        // is no row of seats (2026-12-10, #3198). It may still count from a cell beside it.
                        FurnitureSpec wallFurniture = grid.furniture(n.x(), n.y(), n.z());
                        if ((d[1] == 0 || wallFurniture == null) && scoredWalls.add(n)) {
                            if (wallFurniture != null) furniture.add(new Placed(n, wallFurniture));
                            else if (grid.unworked(n.x(), n.y(), n.z())) unworked++;
                        }
                    }
                }
            }
        }
        for (Placed extra : level.adornments()) {
            if (seen.contains(extra.pos()) || scoredWalls.contains(extra.pos()) || windows.contains(extra.pos()))
                furniture.add(extra);
        }
        // A seat in the shell (a stair, mostly) is one only if the room is over it to sit in: a stair roof or a stair
        // course in the wall is no bench (2026-12-10, #3198).
        furniture.removeIf(f -> "seat".equals(f.spec().category()) && !seen.contains(f.pos())
                && !seen.contains(f.pos().offset(0, 1, 0)));
        return new Room(true, seen, new ArrayList<>(doors), new ArrayList<>(windows), lights.size(), furniture,
                floorArea(seen), scoredWalls.size(), unworked);
    }

    /** A grid that asks the level what each cell is once a scan: the fill and its floor checks ask many times over. */
    private static final class Once implements BlockGrid {
        private final BlockGrid level;
        private final Map<Pos, Kind> kinds = new HashMap<>();

        Once(BlockGrid level) { this.level = level; }

        @Override public Kind kind(int x, int y, int z) {
            return kinds.computeIfAbsent(new Pos(x, y, z), p -> level.kind(x, y, z));
        }

        @Override public Step step(int x, int y, int z) { return level.step(x, y, z); }

        @Override public boolean unworked(int x, int y, int z) { return level.unworked(x, y, z); }

        @Override public FurnitureSpec furniture(int x, int y, int z) { return level.furniture(x, y, z); }
    }

    /**
     * Whether a step up or down from {@code p} to {@code n} passes through a hole in a floor (a ladder hole, a stairwell,
     * an open hatch) rather than through a room's own height: one of the two cells is ringed by floor that the other is
     * not. Floors joined only by such a hole are separate rooms (Ian, 2026-12-11: "separate multiple floors as different
     * areas"). A narrow shaft or corridor is walled the same at every height, so it is not cut.
     */
    static boolean floorHole(BlockGrid grid, Pos p, Pos n) {
        int a = walled(grid, p), b = walled(grid, n);
        return Math.max(a, b) >= HOLE_RING && Math.abs(a - b) >= HOLE_STEP;
    }

    /** A hole in a floor has at least five of its eight neighbours solid, three more than the layer it opens onto. */
    static final int HOLE_RING = 5, HOLE_STEP = 3;

    /** How many of a cell's eight neighbours in its own layer are wall. */
    private static int walled(BlockGrid grid, Pos p) {
        int n = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if ((dx != 0 || dz != 0) && grid.kind(p.x() + dx, p.y(), p.z() + dz) == BlockGrid.Kind.WALL) n++;
            }
        }
        return n;
    }
}
