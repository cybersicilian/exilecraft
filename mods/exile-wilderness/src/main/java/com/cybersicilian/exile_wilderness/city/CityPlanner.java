package com.cybersicilian.exile_wilderness.city;

import com.cybersicilian.exile_wilderness.city.CityPlan.Building;
import com.cybersicilian.exile_wilderness.city.CityPlan.Gate;
import com.cybersicilian.exile_wilderness.city.CityPlan.Tower;
import com.cybersicilian.exile_wilderness.city.CityStyle.BuildingKind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Lays out a city from its style: the wall and its towers and gates, the streets (a grid, square rings, round rings
 * and spokes, or terraces climbing to the seat), the seat in the middle with its plaza, then buildings packed along
 * the streets, each kind in its zone and none on water or steep ground. Every building faces a street at its own
 * height, so every door opens on one.
 */
public final class CityPlanner {
    /** Most the ground may rise across a building's footprint (the seat stands wherever the centre is). */
    static final int MAX_RELIEF = 4;

    private final CityStyle s;
    private final Random rnd;
    private final Terrain terrain;
    private final CityGrid g;
    private final int wallR;
    private final int innerR;
    private final boolean round;

    private CityPlanner(CityStyle s, long seed, Terrain terrain) {
        this.s = s;
        this.rnd = new Random(seed);
        this.terrain = terrain;
        this.g = new CityGrid(s.radius());
        this.wallR = s.wallRadius();
        this.innerR = s.innerRadius();
        this.round = s.round();
    }

    public static CityPlan plan(CityStyle style, long seed, Terrain terrain) {
        return new CityPlanner(style, seed, terrain).run(seed);
    }

    private CityPlan run(long seed) {
        ground();
        streets();
        List<Gate> gates = gates();
        List<Tower> towers = towers(gates);
        List<Building> buildings = new ArrayList<>();
        seat(buildings);
        Terraces.climb(s, g);
        fill(buildings);
        List<int[]> lamps = lamps();
        return new CityPlan(s, seed, g, List.copyOf(buildings), towers, gates, lamps);
    }

    double dist(int x, int z) {
        return s.dist(x, z);
    }

    private void ground() {
        int r = s.radius();
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                double d = dist(x, z);
                g.set(x, z, d <= innerR ? CityGrid.OPEN : d <= wallR ? CityGrid.WALL : CityGrid.OUTSIDE);
            }
        }
        Terraces.raise(s, g);
    }

    // ---- streets -------------------------------------------------------------------------------------------------

    private void streets() {
        CityStyle.Layout l = s.layout();
        int edge = s.edgeLane();
        // A lane just inside the wall, so the wall walk can be reached and no house backs onto it.
        ring(edge, l.lane(), CityGrid.LANE);
        switch (l.kind()) {
            case "rings" -> {
                for (double f : l.rings()) {
                    ring((int) Math.round(innerR * f), l.avenue(), CityGrid.AVENUE);
                }
                avenues(l.avenue());
            }
            case "radial" -> {
                for (int i = 0; i < l.rings().size(); i++) {
                    ring((int) Math.round(innerR * l.rings().get(i)), i == 0 ? l.avenue() : l.lane(), i == 0 ? CityGrid.AVENUE : CityGrid.LANE);
                }
                avenues(l.avenue());
                spokes(l.spokes(), innerR * (l.rings().isEmpty() ? 0.3 : l.rings().get(0)), edge, l.lane());
            }
            case "terraces" -> {
                // A ring street on every terrace below the top; the avenues are the processional stairs up the main
                // axis, and the spokes climb between the lower terraces from the innermost ring street.
                List<Integer> rings = s.terraceStreets();
                for (int radius : rings) {
                    ring(radius, l.lane(), CityGrid.LANE);
                }
                avenues(l.avenue());
                if (!rings.isEmpty()) {
                    spokes(l.spokes(), rings.get(rings.size() - 1), edge, l.lane());
                }
            }
            default -> {
                avenues(l.avenue());
                for (int k = l.laneSpacing(); k < edge - 4; k += l.laneSpacing()) {
                    for (int sign : new int[] {-1, 1}) {
                        int at = sign * k + rnd.nextInt(5) - 2;
                        segment(at, -edge, at, edge, l.lane(), CityGrid.LANE);
                        int bt = sign * k + rnd.nextInt(5) - 2;
                        segment(-edge, bt, edge, bt, l.lane(), CityGrid.LANE);
                    }
                }
            }
        }
    }

    /** Lanes running out from {@code from} to {@code to}, between the avenues. */
    private void spokes(int n, double from, int to, int w) {
        int spokes = Math.max(4, n);
        for (int k = 0; k < spokes; k++) {
            double a = Math.PI * 2 * k / spokes + Math.PI / spokes;
            segment((int) Math.round(Math.cos(a) * from), (int) Math.round(Math.sin(a) * from),
                    (int) Math.round(Math.cos(a) * to), (int) Math.round(Math.sin(a) * to), w, CityGrid.LANE);
        }
    }

    /** The two avenues through the centre, out through the wall to the edge of the grid (the approach). */
    private void avenues(int w) {
        int r = s.radius();
        segment(0, -r, 0, r, w, CityGrid.AVENUE);
        segment(-r, 0, r, 0, w, CityGrid.AVENUE);
    }

    private void segment(int x0, int z0, int x1, int z1, int w, byte type) {
        double half = (w - 1) / 2.0 + 0.01;
        int minX = Math.min(x0, x1) - w;
        int maxX = Math.max(x0, x1) + w;
        int minZ = Math.min(z0, z1) - w;
        int maxZ = Math.max(z0, z1) + w;
        double vx = x1 - x0;
        double vz = z1 - z0;
        double len2 = Math.max(1e-9, vx * vx + vz * vz);
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                double t = Math.max(0, Math.min(1, ((x - x0) * vx + (z - z0) * vz) / len2));
                double px = x0 + t * vx - x;
                double pz = z0 + t * vz - z;
                boolean axis = x0 == x1 || z0 == z1;
                double d = axis ? Math.max(Math.abs(px), Math.abs(pz)) : Math.hypot(px, pz);
                if (d <= (axis ? half : w / 2.0)) {
                    pave(x, z, type);
                }
            }
        }
    }

    private void ring(int radius, int w, byte type) {
        double half = (w - 1) / 2.0 + 0.01;
        for (int x = -radius - w; x <= radius + w; x++) {
            for (int z = -radius - w; z <= radius + w; z++) {
                if (Math.abs(dist(x, z) - radius) <= (round ? w / 2.0 : half)) {
                    pave(x, z, type);
                }
            }
        }
    }

    /** A street over open ground or a lesser street; an avenue through the wall makes a gate, outside an approach. */
    private void pave(int x, int z, byte type) {
        byte v = g.get(x, z);
        if (v == CityGrid.OPEN || (CityGrid.street(v) && v != CityGrid.GATE && v < type)) {
            g.set(x, z, type);
        } else if (type == CityGrid.AVENUE && v == CityGrid.WALL) {
            g.set(x, z, CityGrid.GATE);
        } else if (type == CityGrid.AVENUE && v == CityGrid.OUTSIDE && g.in(x, z)) {
            g.set(x, z, CityGrid.AVENUE);
        }
    }

    // ---- wall ----------------------------------------------------------------------------------------------------

    private List<Gate> gates() {
        Map<Side, int[]> box = new HashMap<>();
        int r = s.radius();
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if (g.get(x, z) == CityGrid.GATE) {
                    final int fx = x;
                    final int fz = z;
                    int[] b = box.computeIfAbsent(Side.toward(x, z), k -> new int[] {fx, fz, fx, fz});
                    b[0] = Math.min(b[0], x);
                    b[1] = Math.min(b[1], z);
                    b[2] = Math.max(b[2], x);
                    b[3] = Math.max(b[3], z);
                }
            }
        }
        List<Gate> out = new ArrayList<>();
        for (Side side : Side.values()) {
            int[] b = box.get(side);
            if (b != null) {
                out.add(new Gate(new Rect(b[0], b[1], b[2], b[3]), side));
            }
        }
        return out;
    }

    private List<Tower> towers(List<Gate> gates) {
        CityStyle.Walls w = s.walls();
        int ts = w.towerSize();
        double mid = wallR - (w.thickness() - 1) / 2.0;
        List<int[]> spots = new ArrayList<>();
        for (Gate gate : gates) { // a tower either side of every gate
            int off = gate.opening().along(gate.out()) / 2 + ts / 2 + 1;
            Side across = gate.out().clockwise();
            int cx = gate.out().dx * (int) Math.round(mid);
            int cz = gate.out().dz * (int) Math.round(mid);
            spots.add(new int[] {cx + across.dx * off, cz + across.dz * off});
            spots.add(new int[] {cx - across.dx * off, cz - across.dz * off});
        }
        double perim = round ? 2 * Math.PI * mid : 8 * mid;
        int n = Math.max(4, (int) Math.round(perim / Math.max(12, w.towerSpacing())));
        for (int k = 0; k < n; k++) {
            double a = Math.PI * 2 * k / n + Math.PI / 4;
            double c = Math.cos(a);
            double sn = Math.sin(a);
            double scale = round ? mid : mid / Math.max(Math.abs(c), Math.abs(sn));
            int x = (int) Math.round(c * scale);
            int z = (int) Math.round(sn * scale);
            if (spots.stream().noneMatch(p -> Math.hypot(p[0] - x, p[1] - z) < ts + 4)
                    && gates.stream().noneMatch(gt -> gt.opening().grow(ts).contains(x, z))) {
                spots.add(new int[] {x, z});
            }
        }
        List<Tower> out = new ArrayList<>();
        for (int[] p : spots) {
            Tower t = new Tower(p[0], p[1], ts, w.towerHeight());
            Rect rr = t.rect();
            for (int x = rr.x0(); x <= rr.x1(); x++) {
                for (int z = rr.z0(); z <= rr.z1(); z++) {
                    if (g.get(x, z) != CityGrid.GATE && g.get(x, z) != CityGrid.AVENUE) {
                        g.set(x, z, CityGrid.TOWER);
                    }
                }
            }
            out.add(t);
        }
        return out;
    }

    // ---- buildings -----------------------------------------------------------------------------------------------

    private void seat(List<Building> out) {
        BuildingKind k = s.kind(s.seat());
        int w = between(k.width());
        int d = between(k.depth());
        Rect rect = Rect.centred(0, 0, w, d);
        int p = s.layout().plaza();
        Rect plaza = rect.grow(p);
        for (int x = plaza.x0(); x <= plaza.x1(); x++) {
            for (int z = plaza.z0(); z <= plaza.z1(); z++) {
                boolean inPlaza = round ? Math.hypot(x, z) <= Math.max(w, d) / 2.0 + p : true;
                byte v = g.get(x, z);
                if (rect.contains(x, z)) {
                    g.set(x, z, CityGrid.OPEN);
                } else if (inPlaza && (v == CityGrid.OPEN || CityGrid.street(v))) {
                    g.set(x, z, CityGrid.PLAZA);
                }
            }
        }
        place(out, k, rect, Side.SOUTH, rect.cx(), rect.z1());
    }

    /** One frontage: an open cell beside a street, and the side the street is on. */
    private record Front(int x, int z, Side side, double f) {
    }

    private void fill(List<Building> out) {
        List<Front> fronts = new ArrayList<>();
        for (int x = -innerR; x <= innerR; x++) {
            for (int z = -innerR; z <= innerR; z++) {
                if (g.get(x, z) != CityGrid.OPEN) {
                    continue;
                }
                for (Side sd : Side.values()) {
                    byte n = g.get(x + sd.dx, z + sd.dz);
                    boolean level = g.height(x + sd.dx, z + sd.dz) == g.height(x, z);
                    if (level && (n == CityGrid.LANE || n == CityGrid.AVENUE || n == CityGrid.PLAZA)) {
                        fronts.add(new Front(x, z, sd, dist(x, z) / innerR));
                        break;
                    }
                }
            }
        }
        java.util.Collections.shuffle(fronts, rnd);
        fronts.sort(Comparator.comparingDouble(fr -> Math.round(fr.f() * 6) / 6.0));
        Map<String, Integer> made = new HashMap<>();
        // The kinds a city must have first, each where its zone wants it; then the rest by weight, centre outward.
        for (BuildingKind k : s.buildings()) {
            for (int i = 0; i < k.min() && !k.id().equals(s.seat()); i++) {
                for (Front fr : fronts) {
                    if (inZone(k, fr.f()) && tryPlace(out, k, fr)) {
                        made.merge(k.id(), 1, Integer::sum);
                        break;
                    }
                }
            }
        }
        for (Front fr : fronts) {
            if (out.size() >= s.target()) {
                break;
            }
            List<BuildingKind> pool = s.buildings().stream()
                    .filter(k -> !k.id().equals(s.seat()) && inZone(k, fr.f()) && made.getOrDefault(k.id(), 0) < k.max())
                    .toList();
            for (int attempt = 0; attempt < 3 && !pool.isEmpty(); attempt++) {
                BuildingKind k = weighted(pool);
                if (tryPlace(out, k, fr)) {
                    made.merge(k.id(), 1, Integer::sum);
                    break;
                }
            }
        }
    }

    static boolean inZone(BuildingKind k, double f) {
        return switch (k.zone()) {
            case "core" -> f <= 0.5;
            case "mid" -> f >= 0.3 && f <= 0.8;
            case "outer" -> f >= 0.6;
            default -> true;
        };
    }

    private BuildingKind weighted(List<BuildingKind> pool) {
        double total = pool.stream().mapToDouble(BuildingKind::weight).sum();
        double pick = rnd.nextDouble() * total;
        for (BuildingKind k : pool) {
            pick -= k.weight();
            if (pick <= 0) {
                return k;
            }
        }
        return pool.get(pool.size() - 1);
    }

    /** How far a building may stand back from its street, along a path to its door. */
    static final int MAX_SETBACK = 8;

    private boolean tryPlace(List<Building> out, BuildingKind k, Front fr) {
        if (g.get(fr.x(), fr.z()) != CityGrid.OPEN) {
            return false;
        }
        int w = between(k.width());
        int d = between(k.depth());
        Side sd = fr.side();
        for (int shrink = 0; shrink < 3; shrink++) {
            int ww = Math.max(k.width()[0], w - 2 * shrink);
            int dd = Math.max(k.depth()[0], d - 2 * shrink);
            // Stand back from the street along a path when the street runs aslant (rings, spokes) or the lot is tight.
            for (int back = 0; back <= MAX_SETBACK; back++) {
                if (back > 0 && g.get(fr.x() - sd.dx * (back - 1), fr.z() - sd.dz * (back - 1)) != CityGrid.OPEN) {
                    break;
                }
                int dx = fr.x() - sd.dx * back;
                int dz = fr.z() - sd.dz * back;
                Rect rect = Rect.fronting(dx, dz, sd, ww, dd);
                if (fits(rect, sd) && Terrain.relief(terrain, rect) <= MAX_RELIEF) {
                    place(out, k, rect, sd, dx, dz);
                    for (int i = 0; i < back; i++) {
                        g.set(fr.x() - sd.dx * i, fr.z() - sd.dz * i, CityGrid.LANE);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    /** Open ground under the rect, and no other building, tower, wall or terrace edge right beside it (an alley between). */
    private boolean fits(Rect rect, Side front) {
        if (!g.open(rect)) {
            return false;
        }
        Rect ring = rect.grow(1);
        for (int x = ring.x0(); x <= ring.x1(); x++) {
            for (int z = ring.z0(); z <= ring.z1(); z++) {
                byte v = g.get(x, z);
                if (v == CityGrid.BUILDING || v == CityGrid.WALL || v == CityGrid.TOWER || v == CityGrid.OUTSIDE || v == CityGrid.LEDGE) {
                    return false;
                }
            }
        }
        return true;
    }

    private void place(List<Building> out, BuildingKind k, Rect rect, Side front, int doorX, int doorZ) {
        int idx = out.size();
        // A template (#3415) is one storey as tall as itself, with no planned rooms: the game places it whole.
        int floors = k.templated() ? 1 : between(k.floors());
        int floorY = Terrain.floor(terrain, rect) + g.height(rect.cx(), rect.cz());
        g.claim(rect, idx, 1);
        List<CityPlan.Room> rooms = k.templated() ? List.of()
                : BuildingPlanner.rooms(s, k, rect, front, doorX, doorZ, floors, rnd);
        out.add(new Building(idx, k, rect, front, floors, k.height(), floorY, doorX, doorZ, rooms));
    }

    private int between(int[] range) {
        int lo = Math.min(range[0], range[1]);
        int hi = Math.max(range[0], range[1]);
        return lo + rnd.nextInt(hi - lo + 1);
    }

    // ---- lamps ---------------------------------------------------------------------------------------------------

    /** Lamp posts at the street's edge, never within a dozen blocks' walk of each other. */
    private List<int[]> lamps() {
        List<int[]> out = new ArrayList<>();
        for (int x = -innerR; x <= innerR; x++) {
            for (int z = -innerR; z <= innerR; z++) {
                byte v = g.get(x, z);
                if (v != CityGrid.OPEN && v != CityGrid.YARD) {
                    continue;
                }
                boolean byStreet = false;
                for (Side sd : Side.values()) {
                    byStreet |= CityGrid.street(g.get(x + sd.dx, z + sd.dz));
                }
                final int fx = x;
                final int fz = z;
                if (byStreet && out.stream().noneMatch(p -> Math.abs(p[0] - fx) + Math.abs(p[1] - fz) < 13)) {
                    out.add(new int[] {x, z});
                }
            }
        }
        return out;
    }
}
