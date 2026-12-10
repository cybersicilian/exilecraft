package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Where one can stand in a room: its floors at every height (a loft, a landing, a sunken hearth, a floor of slabs), the
 * stairs between them and the ladders. {@link Storeys} sorts them into the sheets a plan is drawn on.
 */
public final class RoomFloors {
    /** A floor, stairs by the way they rise, or the foot of a ladder. */
    public enum Kind { FLOOR, EAST, WEST, SOUTH, NORTH, LADDER;
        public boolean stairs() { return this != FLOOR && this != LADDER; }
    }

    /**
     * @param pos    the open cell over it
     * @param height how high it is, in half blocks
     * @param clear  how many open cells stand over it; for a ladder, how many it climbs
     */
    public record Floor(Pos pos, int height, int clear, Kind kind) {}

    private RoomFloors() {}

    public static List<Floor> of(BlockGrid grid, RoomScan.Room room) {
        Set<Pos> in = room.interior();
        List<Floor> out = new ArrayList<>();
        Set<Long> floored = new HashSet<>();
        for (Pos p : in) {
            BlockGrid.Step step = grid.step(p.x(), p.y(), p.z());
            Pos under = p.offset(0, -1, 0);
            boolean held = !in.contains(under);
            if (step.stairs() && rises(grid, in, p, step)) {
                out.add(new Floor(p, 2 * p.y() + 1, run(in, p), Kind.valueOf(step.name())));
                floored.add(column(p));
                continue;
            }
            if (step == BlockGrid.Step.CLIMB && !climbs(grid, in, under)) {
                int n = 1;
                while (climbs(grid, in, p.offset(0, n, 0))) n++;
                out.add(new Floor(p, 2 * p.y(), n, Kind.LADDER));
            }
            if (held && in.contains(p.offset(0, 1, 0))) {
                out.add(floor(grid, in, p));
                floored.add(column(p));
            }
        }
        // a nook too low to stand in still has a floor on the plan
        in.stream().filter(p -> !floored.contains(column(p))).sorted(Comparator.comparingInt(Pos::y)).forEach(p -> {
            if (floored.add(column(p))) out.add(floor(grid, in, p));
        });
        out.sort(Comparator.comparingInt((Floor f) -> f.pos.x()).thenComparingInt(f -> f.pos.z()).thenComparingInt(Floor::height));
        return out;
    }

    private static Floor floor(BlockGrid grid, Set<Pos> in, Pos p) {
        boolean half = grid.step(p.x(), p.y() - 1, p.z()) == BlockGrid.Step.HALF;
        return new Floor(p, 2 * p.y() - (half ? 1 : 0), run(in, p), Kind.FLOOR);
    }

    /** Stairs lead somewhere: onto a block or the next stair up. A chair made of one doesn't. */
    private static boolean rises(BlockGrid grid, Set<Pos> in, Pos p, BlockGrid.Step step) {
        Pos next = p.offset(step.dx, 0, step.dz), up = next.offset(0, 1, 0);
        return in.contains(up) && (!in.contains(next) || grid.step(up.x(), up.y(), up.z()).stairs());
    }

    private static boolean climbs(BlockGrid grid, Set<Pos> in, Pos p) {
        return in.contains(p) && grid.step(p.x(), p.y(), p.z()) == BlockGrid.Step.CLIMB;
    }

    private static int run(Set<Pos> in, Pos p) {
        int n = 1;
        while (in.contains(p.offset(0, n, 0))) n++;
        return n;
    }

    private static long column(Pos p) { return ((long) p.x() << 32) ^ (p.z() & 0xffffffffL); }
}
