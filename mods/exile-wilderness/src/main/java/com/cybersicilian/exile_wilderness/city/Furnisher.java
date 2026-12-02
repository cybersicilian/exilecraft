package com.cybersicilian.exile_wilderness.city;

import com.cybersicilian.exile_wilderness.city.CityPlan.Fit;
import com.cybersicilian.exile_wilderness.city.CityStyle.Item;
import com.cybersicilian.exile_wilderness.city.CityStyle.RoomTemplate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Furnishes one room from its template. The way in sets the room's axis: the focal piece stands against the far wall
 * facing the door, a lane from the door to it stays clear, and the doorways keep a step of floor in front of them.
 * Every room ends up lit: if its fittings give too little light, lamps are hung from the ceiling.
 */
public final class Furnisher {
    /** One light for every this many floor cells, at least. */
    static final int CELLS_PER_LIGHT = 16;

    private final Rect a;
    private final int h;
    private final Random rnd;
    /** 0 free, 1 kept clear (doorway step, ladder), 2 lane (walkable, rugs allowed), 3 taken. */
    private final byte[] floor;
    private final boolean[] high;
    /** Cells with something already standing on top (a lamp on a table). */
    private final java.util.Set<Long> topped = new java.util.HashSet<>();
    private final List<Fit> out = new ArrayList<>();
    private final Side doorSide;
    private final int focalX;
    private final int focalZ;

    private Furnisher(Rect area, List<int[]> doorways, int[] ladder, int airHeight, Random rnd) {
        this.a = area;
        this.h = airHeight;
        this.rnd = rnd;
        this.floor = new byte[area.area()];
        this.high = new boolean[area.area()];
        int[] main = doorways.isEmpty() ? new int[] {area.cx(), area.z1() + 1} : doorways.get(0);
        this.doorSide = sideOf(main[0], main[1]);
        Side back = doorSide.opposite();
        int[] in = inside(main);
        // The focal cell: the middle of the far wall, in line with the door where the room allows.
        int fx = back.alongX() ? in[0] : (back == Side.EAST ? a.x1() : a.x0());
        int fz = back.alongX() ? (back == Side.SOUTH ? a.z1() : a.z0()) : in[1];
        for (int[] d : doorways) {
            int[] c = inside(d);
            Side lateral = sideOf(d[0], d[1]).clockwise();
            mark(c[0], c[1], (byte) 1);
            mark(c[0] + lateral.dx, c[1] + lateral.dz, (byte) 1);
            mark(c[0] - lateral.dx, c[1] - lateral.dz, (byte) 1);
        }
        if (ladder != null) {
            mark(ladder[0], ladder[1], (byte) 1);
        }
        // A doorway in the far wall too (a room between two others): the focal piece moves along the wall.
        Side along = back.clockwise();
        for (int off : new int[] {0, 2, -2, 3, -3, 1, -1}) {
            if (at(fx + along.dx * off, fz + along.dz * off) == 0) {
                fx += along.dx * off;
                fz += along.dz * off;
                break;
            }
        }
        this.focalX = fx;
        this.focalZ = fz;
        // The lane from the main door to the focal cell.
        for (int x = Math.min(in[0], fx), z = Math.min(in[1], fz); ; ) {
            if (at(x, z) == 0) {
                mark(x, z, (byte) 2);
            }
            if (x >= Math.max(in[0], fx) && z >= Math.max(in[1], fz)) {
                break;
            }
            if (x < Math.max(in[0], fx)) {
                x++;
            } else {
                z++;
            }
        }
        mark(fx, fz, (byte) 0);
    }

    public static List<Fit> furnish(RoomTemplate t, Rect area, List<int[]> doorways, int[] ladder, int airHeight, Random rnd) {
        Furnisher f = new Furnisher(area, doorways, ladder, airHeight, rnd);
        for (Item item : t.items()) {
            f.place(item);
        }
        f.light();
        return List.copyOf(f.out);
    }

    // ---- cells ---------------------------------------------------------------------------------------------------

    private int idx(int x, int z) {
        return a.contains(x, z) ? (x - a.x0()) + (z - a.z0()) * a.w() : -1;
    }

    private byte at(int x, int z) {
        int i = idx(x, z);
        return i < 0 ? 3 : floor[i];
    }

    private void mark(int x, int z, byte v) {
        int i = idx(x, z);
        if (i >= 0 && (v == 0 || floor[i] < v || v == 3)) {
            floor[i] = v;
        }
    }

    private boolean free(int x, int z) {
        return at(x, z) == 0;
    }

    /** Which wall of the room a doorway cell is in. */
    private Side sideOf(int x, int z) {
        if (z < a.z0()) {
            return Side.NORTH;
        }
        if (z > a.z1()) {
            return Side.SOUTH;
        }
        return x < a.x0() ? Side.WEST : Side.EAST;
    }

    /** The floor cell just inside a doorway. */
    private int[] inside(int[] d) {
        Side s = sideOf(d[0], d[1]);
        return new int[] {d[0] - s.dx, d[1] - s.dz};
    }

    /** The wall a cell is against (the first found), or null for a cell in the middle of the room. */
    private Side wallOf(int x, int z) {
        if (z == a.z0()) {
            return Side.NORTH;
        }
        if (z == a.z1()) {
            return Side.SOUTH;
        }
        if (x == a.x0()) {
            return Side.WEST;
        }
        return x == a.x1() ? Side.EAST : null;
    }

    private boolean corner(int x, int z) {
        return (x == a.x0() || x == a.x1()) && (z == a.z0() || z == a.z1());
    }

    /** Wall cells in order round the room, starting at the focal cell. */
    private List<int[]> perimeter() {
        List<int[]> ring = new ArrayList<>();
        for (int x = a.x0(); x <= a.x1(); x++) {
            ring.add(new int[] {x, a.z0()});
        }
        for (int z = a.z0() + 1; z <= a.z1(); z++) {
            ring.add(new int[] {a.x1(), z});
        }
        for (int x = a.x1() - 1; x >= a.x0() && a.z1() > a.z0(); x--) {
            ring.add(new int[] {x, a.z1()});
        }
        for (int z = a.z1() - 1; z > a.z0() && a.x1() > a.x0(); z--) {
            ring.add(new int[] {a.x0(), z});
        }
        int start = 0;
        for (int i = 0; i < ring.size(); i++) {
            if (ring.get(i)[0] == focalX && ring.get(i)[1] == focalZ) {
                start = i;
            }
        }
        List<int[]> out = new ArrayList<>(ring.subList(start, ring.size()));
        out.addAll(ring.subList(0, start));
        return out;
    }

    // ---- placing -------------------------------------------------------------------------------------------------

    private void put(Item item, int x, int y, int z, Side facing, String part) {
        out.add(new Fit(item.role(), x, y, z, facing, part, item.loot()));
        if (y == 0) {
            mark(x, z, (byte) 3);
        }
    }

    private void place(Item item) {
        int want = item.count(a.area());
        switch (item.at()) {
            case FOCAL -> {
                if (free(focalX, focalZ)) {
                    put(item, focalX, 0, focalZ, doorSide, null);
                }
            }
            case BESIDE_FOCAL -> {
                Side along = doorSide.clockwise();
                int placed = 0;
                for (int off : new int[] {2, -2, 1, -1, 3, -3}) {
                    int x = focalX + along.dx * off;
                    int z = focalZ + along.dz * off;
                    if (placed < want && free(x, z)) {
                        put(item, x, 0, z, doorSide, null);
                        placed++;
                    }
                }
            }
            case WALL -> spread(item, want, perimeter().stream().filter(c -> !corner(c[0], c[1]) && free(c[0], c[1])).toList(), 0);
            case CORNER -> {
                int[][] cs = {{a.x0(), a.z0()}, {a.x1(), a.z0()}, {a.x0(), a.z1()}, {a.x1(), a.z1()}};
                int placed = 0;
                for (int[] c : cs) {
                    if (placed < want && free(c[0], c[1])) {
                        put(item, c[0], 0, c[1], Side.toward(a.cx() - c[0], a.cz() - c[1]), null);
                        placed++;
                    }
                }
            }
            case CENTER -> {
                List<int[]> cells = new ArrayList<>();
                for (int x = a.x0() + 1; x < a.x1(); x++) {
                    for (int z = a.z0() + 1; z < a.z1(); z++) {
                        if (free(x, z) && (x - a.x0()) % 2 == 1 && (z - a.z0()) % 2 == 1) {
                            cells.add(new int[] {x, z});
                        }
                    }
                }
                spread(item, want, cells, 0);
            }
            case ROW -> rows(item, want);
            case CEILING -> {
                List<int[]> cells = new ArrayList<>();
                for (int x = a.x0() + 1; x <= a.x1() - 1; x += 3) {
                    for (int z = a.z0() + 1; z <= a.z1() - 1; z += 3) {
                        cells.add(new int[] {x, z});
                    }
                }
                if (cells.isEmpty()) {
                    cells.add(new int[] {a.cx(), a.cz()});
                }
                for (int i = 0; i < Math.min(want, cells.size()); i++) {
                    int[] c = cells.get(i * cells.size() / Math.min(want, cells.size()));
                    out.add(new Fit(item.role(), c[0], h - 1, c[1], doorSide, null, null));
                }
            }
            case WALL_HIGH -> {
                List<int[]> cells = perimeter().stream().filter(c -> !corner(c[0], c[1]) && !high[idx(c[0], c[1])]).toList();
                for (int i = 0; i < Math.min(want, cells.size()); i++) {
                    int[] c = cells.get(i * cells.size() / Math.min(want, cells.size()));
                    high[idx(c[0], c[1])] = true;
                    Side wall = wallOf(c[0], c[1]);
                    out.add(new Fit(item.role(), c[0], Math.min(2, h - 1), c[1], wall == null ? doorSide : wall.opposite(), null, null));
                }
            }
            case FLOOR -> {
                int placed = 0;
                for (int x = a.x0(); x <= a.x1() && placed < want; x++) {
                    for (int z = a.z0(); z <= a.z1() && placed < want; z++) {
                        if (at(x, z) == 2) {
                            put(item, x, 0, z, doorSide, null);
                            placed++;
                        }
                    }
                }
            }
            case ON_TABLE, AROUND -> beside(item, want);
        }
    }

    /** Picks want cells evenly from candidates, each facing away from its wall (or toward the door). */
    private void spread(Item item, int want, List<int[]> cells, int y) {
        if (cells.isEmpty() || want <= 0) {
            return;
        }
        int n = Math.min(want, cells.size());
        for (int i = 0; i < n; i++) {
            int[] c = cells.get(i * cells.size() / n);
            if (!free(c[0], c[1])) {
                continue;
            }
            Side wall = wallOf(c[0], c[1]);
            Side inward = "focal".equals(item.face()) ? doorSide.opposite() : doorSide;
            put(item, c[0], y, c[1], wall == null ? inward : wall.opposite(), null);
        }
    }

    /** Two-cell pieces along the long walls, head to the wall, a cell between each. */
    private void rows(Item item, int want) {
        boolean longX = a.w() >= a.d();
        List<Side> walls = longX ? List.of(Side.NORTH, Side.SOUTH) : List.of(Side.WEST, Side.EAST);
        int placed = 0;
        for (int step = 0; placed < want && step < Math.max(a.w(), a.d()); step += 2) {
            for (Side wall : walls) {
                int x = longX ? a.x0() + step : (wall == Side.WEST ? a.x0() : a.x1());
                int z = longX ? (wall == Side.NORTH ? a.z0() : a.z1()) : a.z0() + step;
                int fx = x - wall.dx;
                int fz = z - wall.dz;
                if (placed < want && free(x, z) && free(fx, fz)) {
                    put(item, x, 0, z, wall, "head");
                    put(item, fx, 0, fz, wall, "foot");
                    placed++;
                }
            }
        }
    }

    /** On top of, or round, pieces already placed with the near role. */
    private void beside(Item item, int want) {
        List<Fit> anchors = out.stream().filter(f -> f.role().equals(item.near()) && f.y() == 0 && !"foot".equals(f.part())).toList();
        int placed = 0;
        for (Fit anchor : anchors) {
            if (placed >= want) {
                return;
            }
            if (item.at() == CityStyle.Spot.ON_TABLE) {
                if (topped.add(((long) anchor.x() << 32) ^ (anchor.z() & 0xffffffffL))) {
                    out.add(new Fit(item.role(), anchor.x(), 1, anchor.z(), anchor.facing(), null, null));
                    placed++;
                }
                continue;
            }
            for (Side s : Side.values()) {
                int x = anchor.x() + s.dx;
                int z = anchor.z() + s.dz;
                if (placed < want && free(x, z)) {
                    put(item, x, 0, z, s.opposite(), null);
                    placed++;
                }
            }
        }
    }

    /** Hangs lamps until the room has one light for every CELLS_PER_LIGHT floor cells. */
    private void light() {
        long lights = out.stream().filter(f -> lit(f.role())).count();
        int need = Math.max(1, (a.area() + CELLS_PER_LIGHT - 1) / CELLS_PER_LIGHT);
        if (lights >= need) {
            return;
        }
        Item lamp = new Item("lamp_hanging", CityStyle.Spot.CEILING, (int) (need - lights), 0, 64, null, null, null, "furnisher");
        place(lamp);
    }

    /** Roles that give light, by name: lamps, candles, braziers, lanterns, hearths, fires. */
    public static boolean lit(String role) {
        return role.contains("lamp") || role.contains("candle") || role.contains("brazier") || role.contains("lantern")
                || role.contains("hearth") || role.contains("fire") || role.contains("chandelier");
    }
}
