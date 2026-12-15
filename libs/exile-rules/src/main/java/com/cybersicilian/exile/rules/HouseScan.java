package com.cybersicilian.exile.rules;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Finds a whole house: the room you start in, and every enclosed room reached from it through a door (Design tab:
 * towns are freeform, so a house is whatever rooms you join with doors). Each door is tried from both sides; a side
 * that escapes the volume limit is outdoors and makes that door a front door. Hallways and closets that fail the
 * room rule still join the house and carry the walk on, they just don't score.
 */
public final class HouseScan {
    /** The most rooms one house holds; a bigger building is several houses. */
    public static final int MAX_ROOMS = 12;

    /**
     * @param rooms      the rooms, the start room first
     * @param frontDoors door blocks with outdoors on one side
     */
    public record House(List<RoomScan.Room> rooms, List<Pos> frontDoors) {
        public boolean valid() { return !rooms.isEmpty(); }

        /** Every interior position in the house. */
        public Set<Pos> interior() {
            Set<Pos> all = new HashSet<>();
            for (RoomScan.Room r : rooms) all.addAll(r.interior());
            return all;
        }

        /** Inclusive bounds {minX, minY, minZ, maxX, maxY, maxZ}, or null for no rooms. */
        public int[] bounds() { return HouseScan.bounds(interior()); }
    }

    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}};

    private HouseScan() {}

    public static House scan(BlockGrid grid, Pos start, int maxVolume) { return scan(grid, start, maxVolume, p -> true); }

    /**
     * As {@link #scan(BlockGrid, Pos, int)}, each room filled {@code within} a bound ({@link RoomScan#scan(BlockGrid, Pos,
     * int, Predicate)}): an opening on the bound is tried like a door, and the far side, out of bounds, makes it a front door.
     */
    public static House scan(BlockGrid grid, Pos start, int maxVolume, Predicate<Pos> within) {
        RoomScan.Room first = RoomScan.scan(grid, start, maxVolume, within);
        return fromFirst(grid, first, maxVolume, within);
    }

    /** Continues a house walk from an already-scanned seed room without rescanning that first room (#3419). */
    public static House fromFirst(BlockGrid grid, RoomScan.Room first, int maxVolume) {
        return fromFirst(grid, first, maxVolume, p -> true);
    }

    /** Continues a house walk from an already-scanned seed room, bounded by {@code within}. */
    public static House fromFirst(BlockGrid grid, RoomScan.Room first, int maxVolume, Predicate<Pos> within) {
        List<RoomScan.Room> rooms = new ArrayList<>();
        Set<Pos> inside = new HashSet<>();
        Set<Pos> outdoors = new HashSet<>();
        Set<Pos> front = new HashSet<>();
        Set<Pos> triedDoors = new HashSet<>();
        ArrayDeque<RoomScan.Room> queue = new ArrayDeque<>();
        List<RoomScan.Room> home = storeys(grid, first, maxVolume, within, MAX_ROOMS, inside, outdoors);
        if (home.isEmpty()) return new House(List.of(), List.of());
        for (RoomScan.Room r : home) { rooms.add(r); inside.addAll(r.interior()); queue.add(r); }
        while (!queue.isEmpty()) {
            RoomScan.Room room = queue.poll();
            for (Pos door : room.doors()) {
                if (!triedDoors.add(door)) continue;
                if (floorHole(grid, door, within)) continue;   // walked with its room, by storeys()
                for (int[] s : SIDES) {
                    Pos seed = door.offset(s[0], s[1], s[2]);
                    if (inside.contains(seed)) continue;
                    if (outdoors.contains(seed)) { front.add(door); continue; }
                    if (grid.kind(seed.x(), seed.y(), seed.z()) != BlockGrid.Kind.OPEN) continue;
                    if (rooms.size() >= MAX_ROOMS) continue;
                    List<RoomScan.Room> next = storeys(grid, RoomScan.scan(grid, seed, maxVolume, within), maxVolume,
                            within, MAX_ROOMS - rooms.size(), inside, outdoors);
                    if (next.isEmpty()) {
                        front.add(door);
                        continue;
                    }
                    for (RoomScan.Room r : next) { rooms.add(r); inside.addAll(r.interior()); queue.add(r); }
                }
            }
        }
        return new House(List.copyOf(rooms), List.copyOf(front));
    }

    /**
     * Whether a room's opening is a hole in a floor ({@link RoomScan#floorHole}): open, with no door in it, and inside
     * the bound. An opening on the bound is the other kind ({@link #scan(BlockGrid, Pos, int, Predicate)}).
     */
    private static boolean floorHole(BlockGrid grid, Pos door, Predicate<Pos> within) {
        return grid.kind(door.x(), door.y(), door.z()) != BlockGrid.Kind.DOOR && within.test(door);
    }

    /**
     * A room and the storeys over and under it: every room reached from {@code first} through holes in floors, at most
     * {@code limit} of them. A floor hole splits storeys into rooms of their own (Ian, 2026-12-11), but no door closes
     * it, so the air on both sides is one: if any of them is open (the fill escapes the volume limit, as up a chimney
     * or a roof hatch to the sky), all of them are, and this adds their cells to {@code outdoors} and returns none.
     * Before the storey rule one fill covered them and leaked the same way.
     */
    private static List<RoomScan.Room> storeys(BlockGrid grid, RoomScan.Room first, int maxVolume, Predicate<Pos> within,
                                               int limit, Set<Pos> inside, Set<Pos> outdoors) {
        List<RoomScan.Room> group = new ArrayList<>();
        Set<Pos> cells = new HashSet<>(first.interior());
        Set<Pos> tried = new HashSet<>();
        boolean open = !first.enclosed();
        group.add(first);
        for (int i = 0; i < group.size() && !open; i++) {
            for (Pos door : group.get(i).doors()) {
                if (open) break;
                if (!floorHole(grid, door, within) || !tried.add(door)) continue;
                for (int[] s : SIDES) {
                    Pos seed = door.offset(s[0], s[1], s[2]);
                    if (cells.contains(seed) || inside.contains(seed)) continue;
                    if (outdoors.contains(seed)) { open = true; break; }
                    if (grid.kind(seed.x(), seed.y(), seed.z()) != BlockGrid.Kind.OPEN) continue;
                    if (group.size() >= limit) continue;
                    RoomScan.Room next = RoomScan.scan(grid, seed, maxVolume, within);
                    cells.addAll(next.interior());
                    if (!next.enclosed()) { open = true; break; }
                    group.add(next);
                }
            }
        }
        if (open) {
            outdoors.addAll(cells);
            return List.of();
        }
        return group;
    }

    static int[] bounds(Set<Pos> cells) {
        if (cells.isEmpty()) return null;
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (Pos p : cells) {
            b[0] = Math.min(b[0], p.x()); b[1] = Math.min(b[1], p.y()); b[2] = Math.min(b[2], p.z());
            b[3] = Math.max(b[3], p.x()); b[4] = Math.max(b[4], p.y()); b[5] = Math.max(b[5], p.z());
        }
        return b;
    }

    /** Inclusive bounds of one room, as {@link House#bounds()}. */
    public static int[] bounds(RoomScan.Room room) { return bounds(room.interior()); }

    /**
     * The floor plan of a room: each (x, z) column it covers, once, as {@code x << 16 | z & 0xffff} relative to
     * ({@code originX}, {@code originZ}). The Ledger draws houses from these.
     */
    public static int[] plan(RoomScan.Room room, int originX, int originZ) {
        Set<Integer> cols = new HashSet<>();
        for (Pos p : room.interior()) cols.add(((p.x() - originX) << 16) | ((p.z() - originZ) & 0xffff));
        int[] out = new int[cols.size()];
        int i = 0;
        for (int c : cols) out[i++] = c;
        java.util.Arrays.sort(out);
        return out;
    }
}
