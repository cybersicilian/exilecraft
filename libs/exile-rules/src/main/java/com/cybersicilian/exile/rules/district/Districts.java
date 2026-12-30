package com.cybersicilian.exile.rules.district;

import com.cybersicilian.exile.rules.command.WallPlan;
import com.cybersicilian.exile.rules.work.WorkPriority;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A town's district book (docs/plans/districts.md § 3, § 4): districts painted, grown, erased and named from the
 * Command Post. Each cell belongs to one district, except that a road (a drawn line) may cross the others. Painting a
 * box over a district of the same kind grows it (two it touches become one); cells of another kind are left as they
 * are. Every change asks {@link Ground} first, so the caller keeps the post's rules (in sight, on the town's land).
 * No Minecraft types.
 */
public final class Districts {
    /** The longest side one dragged box paints or erases. */
    public static final int MAX_SIDE = 64;
    /** Road widths the tray's peg offers. */
    public static final int NARROW = 3, WIDE = 5;
    /** Within this many blocks of the hall a district is "Central" rather than named for a direction. */
    static final int CENTRAL = 16;

    /** Whether a cell may be painted or erased now (in sight of the post, on the town's land). */
    @FunctionalInterface
    public interface Ground {
        boolean allows(int x, int z);
    }

    /** One district: its kind, name and cells; a road also has its width and the line it was drawn along. */
    public static final class District {
        public final int id;
        public final DistrictKind kind;
        public final Cells cells;
        String name;
        int width;
        /** A road's drawn points, {x, z} pairs flattened in order (D4, #2446); empty for other kinds. */
        int[] line = new int[0];
        /** A road's surface heights, one a column of its line, planned once ({@link #plan}); empty until then. */
        int[] plan = new int[0];
        /** The kind's setting, as its row's peg sets it (#2466): a woodlot's sapling, a field's seed, a pit's depth; "" for the default. */
        String peg = "";
        private WorkPriority priority = WorkPriority.NORMAL;

        public WorkPriority priority() { return priority; }
        public boolean paused() { return priority == WorkPriority.OFF; }

        public boolean productive() {
            return switch (kind) {
                case WOODLOT, FIELD, MINE, ROAD, PASTURE, FISHERY, GARDEN, HUNTING_GROUND, STOCKPILE -> true;
                default -> false;
            };
        }
        private final List<WoodlotPlan.Plant> plantings = new ArrayList<>();

        public List<WoodlotPlan.Plant> plantings() { return List.copyOf(plantings); }

        public boolean renew(WoodlotPlan.Plant tree) {
            if (kind != DistrictKind.WOODLOT || !tree.valid() || plantings.size() >= WoodlotPlan.Plant.LIMIT
                    || plantings.stream().anyMatch(old -> old.stump() == tree.stump())) return false;
            return plantings.add(tree);
        }

        public boolean planted(WoodlotPlan.Plant tree) { return plantings.remove(tree); }

        private final List<WoodlotPlan.Cut> cuts = new ArrayList<>();

        public List<WoodlotPlan.Cut> cuts() { return List.copyOf(cuts); }

        /** Replace the remaining logs for one surveyed trunk. Empty means finished. */
        public void cut(WoodlotPlan.Cut cut) {
            if (kind != DistrictKind.WOODLOT) return;
            cuts.removeIf(old -> old.stump() == cut.stump());
            if (cut.valid() && cuts.size() < 32) cuts.add(cut);
        }

        District(int id, DistrictKind kind, String name, Cells cells, int width) {
            this.id = id;
            this.kind = kind;
            this.name = name;
            this.cells = cells;
            this.width = width;
        }

        public String name() { return name; }
        public String peg() { return peg; }
        public int width() { return width; }

        /** A road's drawn points in order, as {x, z} pairs. */
        public List<int[]> line() {
            List<int[]> out = new ArrayList<>();
            for (int i = 0; i + 1 < line.length; i += 2) out.add(new int[] {line[i], line[i + 1]});
            return out;
        }

        /** The drawn points flattened, for the save. */
        public int[] packedLine() { return line.clone(); }

        /** The heights a road is laid at, or empty before its first planning. */
        public int[] plan() { return plan.clone(); }

        /**
         * Keeps the heights a road is laid at. They are worked out once, from the ground as it was before the road:
         * half a road is ground too, and planning again from it creeps the climbs along until the hill is gone.
         */
        public void plan(int[] heights) { plan = heights.clone(); }
    }

    private final List<District> list = new ArrayList<>();
    private int nextId = 1;

    public List<District> all() {
        return List.copyOf(list);
    }

    public Optional<District> get(int id) {
        return list.stream().filter(d -> d.id == id).findFirst();
    }

    /** The district (not a road) that owns the cell. */
    public Optional<District> owner(int x, int z) {
        for (District d : list) if (!d.kind.crosses() && d.cells.contains(x, z)) return Optional.of(d);
        return Optional.empty();
    }

    /** The town's biggest district of a kind, by cells: where its market gathers, for a commercial one (D6, #2448). */
    public Optional<District> largest(DistrictKind kind) {
        District best = null;
        for (District d : list) if (d.kind == kind && (best == null || d.cells.size() > best.cells.size())) best = d;
        return Optional.ofNullable(best);
    }

    /** How far from a district's middle its people may wander: half its side, as a square of its cells, 4 to 16. */
    public static int roam(District d) {
        return Math.max(4, Math.min(16, (int) Math.ceil(Math.sqrt(d.cells.size()) / 2)));
    }

    /** Every district holding the cell, roads included. */
    public List<District> at(int x, int z) {
        List<District> out = new ArrayList<>();
        for (District d : list) if (d.cells.contains(x, z)) out.add(d);
        return out;
    }

    /**
     * Paints the box from (x0, z0) to (x1, z1) (each side at most {@link #MAX_SIDE}) as {@code kind}: grows the district
     * of that kind it overlaps, else makes a new one named for where it lies from the hall. Returns the district
     * painted, or empty when no cell could be (none allowed, all owned by another kind). A road is drawn with
     * {@link #road}.
     */
    public Optional<District> paint(DistrictKind kind, int x0, int z0, int x1, int z1, Ground ground, int hallX, int hallZ) {
        if (kind.crosses()) throw new IllegalArgumentException("a road is drawn as a line: Districts.road");
        List<int[]> free = new ArrayList<>();
        List<District> same = new ArrayList<>();
        box(x0, z0, x1, z1, (x, z) -> {
            if (!ground.allows(x, z)) return;
            Optional<District> o = owner(x, z);
            if (o.isEmpty()) free.add(new int[] {x, z});
            else if (o.get().kind == kind && !same.contains(o.get())) same.add(o.get());
        });
        if (free.isEmpty() && same.size() < 2) return same.stream().findFirst();
        District into = same.isEmpty() ? create(kind, 0) : same.get(0);
        for (int i = 1; i < same.size(); i++) {   // one painted box joins the districts it touches
            District other = same.get(i);
            other.cells.forEach(into.cells::add);
            other.cuts.forEach(into::cut);
            other.plantings.forEach(into::renew);
            list.remove(other);
        }
        for (int[] c : free) into.cells.add(c[0], c[1]);
        if (same.isEmpty()) into.name = name(kind, into.cells.middle(), hallX, hallZ);
        return Optional.of(into);
    }

    /**
     * Draws a road through {@code points} ({x, z} pairs, in order), {@code width} wide ({@link #NARROW} or
     * {@link #WIDE}), over whatever districts it crosses. Returns the new road, or empty when no cell was allowed.
     */
    public Optional<District> road(List<int[]> points, int width, Ground ground, int hallX, int hallZ) {
        int w = width >= WIDE ? WIDE : NARROW, r = w / 2;
        District road = new District(0, DistrictKind.ROAD, "", new Cells(), w);
        for (int i = 0; i < points.size(); i++) {
            int[] a = points.get(i), b = points.get(Math.min(i + 1, points.size() - 1));
            for (WallPlan.Column c : WallPlan.line(a[0], a[1], b[0], b[1])) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (ground.allows(c.x() + dx, c.z() + dz)) road.cells.add(c.x() + dx, c.z() + dz);
                    }
                }
            }
        }
        if (road.cells.isEmpty()) return Optional.empty();
        District made = create(DistrictKind.ROAD, w);
        road.cells.forEach(made.cells::add);
        made.line = new int[points.size() * 2];
        for (int i = 0; i < points.size(); i++) {
            made.line[2 * i] = points.get(i)[0];
            made.line[2 * i + 1] = points.get(i)[1];
        }
        made.name = name(DistrictKind.ROAD, made.cells.middle(), hallX, hallZ);
        return Optional.of(made);
    }

    /** Strikes the box's allowed cells off every district (roads too); a district left empty is gone. Returns the count. */
    public int erase(int x0, int z0, int x1, int z1, Ground ground) {
        int[] n = {0};
        box(x0, z0, x1, z1, (x, z) -> {
            if (!ground.allows(x, z)) return;
            for (District d : list) if (d.cells.remove(x, z)) n[0]++;
        });
        list.removeIf(d -> d.cells.isEmpty());
        return n[0];
    }

    /** Change the next assignment, keeping the boundary, peg, and harvest history intact. */
    public boolean priority(int id, WorkPriority expected, WorkPriority change) {
        var d = get(id).orElse(null);
        if (d == null || !d.productive() || change == null || change == expected || d.priority != expected) return false;
        d.priority = change;
        return true;
    }

    /** Renames a district; a blank name is refused. */
    public boolean rename(int id, String name) {
        String n = name == null ? "" : name.strip();
        if (n.isEmpty() || n.length() > 32) return false;
        Optional<District> d = get(id);
        d.ifPresent(x -> x.name = n);
        return d.isPresent();
    }

    /** Sets a district's peg ("" for its default, at most 64 characters); false when there is no such district. */
    public boolean peg(int id, String value) {
        String v = value == null ? "" : value.strip();
        if (v.length() > 64) return false;
        Optional<District> d = get(id);
        d.ifPresent(x -> x.peg = v);
        return d.isPresent();
    }

    /** Puts back a saved district as it was. */
    public District restore(int id, DistrictKind kind, String name, Cells cells, int width) {
        return restore(id, kind, name, cells, width, new int[0]);
    }

    /** As {@link #restore(int, DistrictKind, String, Cells, int)}, with a road's drawn points (flattened {x, z}). */
    public District restore(int id, DistrictKind kind, String name, Cells cells, int width, int[] line) {
        District d = new District(id, kind, name, cells, width);
        d.line = line.clone();
        list.removeIf(x -> x.id == id);
        list.add(d);
        nextId = Math.max(nextId, id + 1);
        return d;
    }

    private District create(DistrictKind kind, int width) {
        District d = new District(nextId++, kind, "", new Cells(), width);
        list.add(d);
        return d;
    }

    /** "East Woodlot", "Central Field"; a second of the same gets " II", and so on. */
    String name(DistrictKind kind, int[] middle, int hallX, int hallZ) {
        String base = direction(middle[0] - hallX, middle[1] - hallZ) + " " + label(kind);
        String n = base;
        for (int i = 2; taken(n); i++) n = base + " " + roman(i);
        return n;
    }

    private boolean taken(String name) {
        for (District d : list) if (name.equals(d.name)) return true;
        return false;
    }

    static String direction(int dx, int dz) {
        if (Math.abs(dx) < CENTRAL && Math.abs(dz) < CENTRAL) return "Central";
        double a = Math.toDegrees(Math.atan2(dx, -dz));   // 0 = north (-z), 90 = east (+x)
        String[] eight = {"North", "Northeast", "East", "Southeast", "South", "Southwest", "West", "Northwest"};
        return eight[(int) Math.floorMod(Math.round(a / 45.0), 8)];
    }

    static String label(DistrictKind kind) {
        return switch (kind) {
            case WOODLOT -> "Woodlot";
            case FIELD -> "Field";
            case MINE -> "Pit";
            case ROAD -> "Road";
            case RESIDENTIAL -> "Homes";
            case COMMERCIAL -> "Market";
            case PASTURE -> "Pasture";
            case STOCKPILE -> "Yard";
            case WORKSHOP -> "Workshops";
            case FISHERY -> "Fishery";
            case GARDEN -> "Garden";
            case HUNTING_GROUND -> "Hunting Ground";
        };
    }

    private static String roman(int n) {
        String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n < r.length ? r[n] : Integer.toString(n);
    }

    @FunctionalInterface
    public interface CellVisit {
        void at(int x, int z);
    }

    /** The bounded footprint shared by paint, erase and their read-only previews. */
    public static void box(int x0, int z0, int x1, int z1, CellVisit visit) {
        long ax = Math.min(x0, x1), bx = Math.min(Math.max(x0, x1), ax + MAX_SIDE - 1);
        long az = Math.min(z0, z1), bz = Math.min(Math.max(z0, z1), az + MAX_SIDE - 1);
        for (long x = ax; x <= bx; x++) for (long z = az; z <= bz; z++) visit.at((int) x, (int) z);
    }
}
