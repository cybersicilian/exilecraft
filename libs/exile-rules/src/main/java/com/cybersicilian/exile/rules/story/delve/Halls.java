package com.cybersicilian.exile.rules.story.delve;

import com.cybersicilian.exile.rules.realm.calc.Dice;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Box;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Cell;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Corridor;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Thing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The architecture around a delve's storied rooms, as a Skyrim tomb has it (Ian, 2026-12-10: "make sure these dungeons
 * are skyrimesque and randomly generated"). The plan ({@link Delves}) says what the history left; this dresses the way
 * through it, seeded by the world seed and the site like the rest of the layout, so every world lays every delve its
 * own way:
 *
 * <ul>
 *   <li><b>Burial niches</b> line the catacomb passages, alternate sides, a body lying in each. The nameless dead of a
 *       rising ({@link Rising#nameless}) burst out of the niches nearest their room.</li>
 *   <li><b>Dart traps</b>: a pressure plate on a passage floor beside a dispenser in the wall. Both are in plain sight
 *       for whoever looks (diegetic tells): no hidden instant deaths.</li>
 *   <li><b>The way back</b>: from the deepest room a ladder climbs to a tunnel over the delve that drops to an iron hatch
 *       in the threshold's ceiling, opened by a lever on the tunnel side only. Reach the end, and the walk out is
 *       short.</li>
 *   <li><b>The puzzle gate</b> (Ian, 2026-12-11: "Yes, a puzzle gate", #3158): bars shut the doorway of the hoard.
 *       Three dials hang on the walls before it, each turned to one of eight bearings; the gate opens when they show
 *       the three bearings carved on the threshold's wall. The answer is the world's and the site's own.</li>
 * </ul>
 *
 * <p>Nothing here holds a claim about the history (lore-generation rule 4): niches hold the nameless, never a ledger
 * person, and traps and tunnels are masonry. Pure: only {@link Dice} hashes of the seed.
 */
public final class Halls {
    /** Passage cells kept bare at each end, so doorways stay clear. */
    static final int END_CLEAR = 2;
    private static final int SALT = 0x4A11;
    private static final int NICHE = 1, DART = 2, SPOT = 3, SIGN = 4, WALL = 5;
    /** The four ways a wall can lie beside a cell. */
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private Halls() {
    }

    /** All a delve's halls hold. */
    public record Dress(List<Niche> niches, List<Dart> darts, Optional<Shortcut> shortcut, Optional<Gate> gate) {
        public Dress {
            niches = List.copyOf(niches);
            darts = List.copyOf(darts);
        }

        public static final Dress NONE = new Dress(List.of(), List.of(), Optional.empty(), Optional.empty());
    }

    /**
     * A burial niche: the open cell in a passage wall at waist height, beside the passage cell {@code before}, opening
     * along ({@code -dx}, {@code -dz}) toward it; its back is one further along ({@code dx}, {@code dz}).
     */
    public record Niche(int corridor, Cell at, Cell before, int dx, int dz) {
    }

    /** A dart trap: a pressure plate on {@code plate} and a dispenser in the wall at {@code dispenser}, facing it. */
    public record Dart(int corridor, Cell plate, Cell dispenser) {
        /** The way the dispenser faces: from it to the plate. */
        public int dx() {
            return plate.x() - dispenser.x();
        }

        public int dz() {
            return plate.z() - dispenser.z();
        }
    }

    /**
     * The way back: a ladder from {@code foot} (a floor cell of the deepest room, its ladder on the wall at
     * {@code foot.x + footSide}) up to the tunnel at height {@code top}; the tunnel {@code run}, from over the foot to
     * over the hatch; and down to {@code hatch}, an iron trapdoor in the threshold's ceiling, a ladder under it on the
     * wall at {@code hatch.x + hatchSide}. The lever sits in the tunnel shaft just over the hatch.
     */
    public record Shortcut(Cell foot, int footSide, int top, List<Cell> run, Cell hatch, int hatchSide) {
        public Shortcut {
            run = List.copyOf(run);
        }
    }

    /**
     * A sign on a wall: the open cell {@code at} it hangs in, facing ({@code dx}, {@code dz}) out of the wall behind
     * it, which is the cell one step the other way.
     */
    public record Dial(Cell at, int dx, int dz) {
        /** The wall cell the sign hangs on. */
        public Cell wall() {
            return new Cell(at.x() - dx, at.y(), at.z() - dz);
        }
    }

    /**
     * The puzzle gate: bars in the doorway of the hoard, at the last cell {@code at} of passage {@code corridor}
     * (which runs along z there, so the bars span x). The {@code dials} hang before it in the order they are walked
     * past, each showing one of {@link #SIGNS} bearings and starting at bearing 0. The {@code clue} hangs on a wall of
     * the threshold, read left to right, and shows the {@code answer}: the bearing of each dial in turn. No bearing of
     * an answer is 0, so a gate nobody has touched is shut on every dial.
     */
    public record Gate(int corridor, Cell at, List<Dial> dials, List<Dial> clue, List<Integer> answer) {
        /** Bearings a dial can show. */
        public static final int SIGNS = 8;
        /** Dials at a gate, and signs in its clue. */
        public static final int DIALS = 3;

        public Gate {
            dials = List.copyOf(dials);
            clue = List.copyOf(clue);
            answer = List.copyOf(answer);
        }

        /** True when the dials, in their order, show the answer. */
        public boolean opens(List<Integer> shown) {
            return answer.equals(shown);
        }
    }

    /** Dresses a laid delve's passages, shuts its hoard and finds its way back. */
    public static Dress dress(Delve d, long seed, List<Box> boxes, List<Corridor> corridors, List<Thing> things,
                              Cell entrance) {
        Set<Cell> rooms = new HashSet<>();   // every room cell, walls, floor and ceiling included
        for (Box b : boxes) shell(rooms, b);
        List<Set<Cell>> rings = new ArrayList<>();
        Set<Cell> air = new HashSet<>();      // every cell anyone walks through
        for (Corridor c : corridors) {
            Set<Cell> r = new HashSet<>();
            for (Cell p : c.path()) {
                ring(r, p);
                for (int y = p.y(); y <= p.y() + 2; y++) air.add(new Cell(p.x(), y, p.z()));
            }
            rings.add(r);
        }
        for (Box b : boxes) {
            for (int x = b.min().x(); x <= b.max().x(); x++) {
                for (int y = b.min().y(); y <= b.max().y(); y++) {
                    for (int z = b.min().z(); z <= b.max().z(); z++) air.add(new Cell(x, y, z));
                }
            }
        }
        Set<Cell> solid = new HashSet<>(rooms);
        rings.forEach(solid::addAll);
        Optional<Shortcut> way = shortcut(d, boxes, corridors, things, entrance, solid);
        Optional<Gate> gate = gate(d, seed, boxes, corridors, things, entrance, way, rooms, air);
        Set<Cell> taken = new HashSet<>();
        gate.ifPresent(g -> {              // no niche or dispenser is cut where the gate or a dial's wall stands
            taken.add(g.at());
            g.dials().forEach(dial -> taken.add(dial.wall()));
        });
        List<Niche> niches = new ArrayList<>();
        List<Dart> darts = new ArrayList<>();
        int site = d.site().id().v();
        for (int k = 0; k < corridors.size(); k++) {
            List<Cell> path = corridors.get(k).path();
            boolean trap = roll(seed, site, k, DART) < 0.5;
            int trapAt = END_CLEAR + 1 + (int) Math.floorMod(Dice.hash(seed, site, k, SALT + SPOT),
                    (long) Math.max(1, path.size() - 2 * END_CLEAR - 2));
            int side = 0;
            for (int i = END_CLEAR; i < path.size() - END_CLEAR; i++) {
                Cell p = path.get(i), a = path.get(i - 1), b = path.get(i + 1);
                if (a.y() != p.y() || b.y() != p.y()) continue;               // no niche or trap on a stair
                int ax = b.x() - a.x(), az = b.z() - a.z();
                if (Math.abs(ax) + Math.abs(az) != 2 || (ax != 0 && az != 0)) continue;   // straight runs only
                int sx = az != 0 ? 1 : 0, sz = ax != 0 ? 1 : 0;              // across the run
                if (trap && i >= trapAt) {
                    trap = false;
                    int s = roll(seed, site, k * 31 + i, SPOT) < 0.5 ? 1 : -1;
                    Cell disp = new Cell(p.x() + s * sx, p.y(), p.z() + s * sz);
                    if (cuts(disp, k, rooms, rings, air, taken) && !taken.contains(p)) {
                        taken.add(p);
                        taken.add(disp);
                        darts.add(new Dart(k, p, disp));
                        continue;
                    }
                }
                if (roll(seed, site, k * 31 + i, NICHE) < 0.3) continue;
                int s = (side++ % 2 == 0) ? 1 : -1;
                Cell at = new Cell(p.x() + s * sx, p.y() + 1, p.z() + s * sz);
                Cell back = new Cell(at.x() + s * sx, at.y(), at.z() + s * sz);
                if (!cuts(at, k, rooms, rings, air, taken) || air.contains(back) || rooms.contains(back)
                        || taken.contains(back)) continue;
                taken.add(at);
                taken.add(back);
                niches.add(new Niche(k, at, p, s * sx, s * sz));
            }
        }
        return new Dress(niches, darts, way, gate);
    }

    /**
     * The puzzle gate, if the delve has a hoard down a passage: bars in the hoard's doorway, three dials on the walls
     * before it and the answer on the threshold's wall. None when a hoard is the threshold itself, or (rarely) when
     * the walls leave no room for three dials or three signs.
     */
    static Optional<Gate> gate(Delve d, long seed, List<Box> boxes, List<Corridor> corridors, List<Thing> things,
                               Cell entrance, Optional<Shortcut> way, Set<Cell> rooms, Set<Cell> air) {
        Optional<Delve.Room> threshold = d.rooms(Delve.Room.Kind.THRESHOLD).stream().findFirst();
        if (threshold.isEmpty()) return Optional.empty();
        Box tb = box(boxes, threshold.get().id());
        if (tb == null) return Optional.empty();
        int site = d.site().id().v();
        Set<Cell> stood = new HashSet<>();   // floor cells something stands on
        things.forEach(t -> stood.add(t.at()));
        for (Delve.Room hoard : d.rooms(Delve.Room.Kind.HOARD)) {
            for (int k = 0; k < corridors.size(); k++) {
                Corridor c = corridors.get(k);
                if (c.to() != hoard.id() || c.path().size() < 2) continue;
                List<Dial> dials = dials(c, box(boxes, c.from()), rooms, air, stood);
                List<Dial> clue = clue(tb, seed, site, entrance, way, air, stood);
                if (dials.size() < Gate.DIALS || clue.size() < Gate.DIALS) continue;
                List<Integer> answer = new ArrayList<>();
                for (int i = 0; i < Gate.DIALS; i++) {
                    answer.add(1 + (int) Math.floorMod(Dice.hash(seed, site, i, SALT + SIGN), (long) (Gate.SIGNS - 1)));
                }
                return Optional.of(new Gate(k, c.path().get(c.path().size() - 1), dials, clue, answer));
            }
        }
        return Optional.empty();
    }

    /**
     * Three dials before a gate, in the order they are walked past: on the passage's own walls at eye height, the
     * nearest the gate first, and where the passage is too short for three, beside its doorway in the room it leaves.
     * Never in a doorway (its door stands there) and never on a wall someone walks through.
     */
    private static List<Dial> dials(Corridor c, Box from, Set<Cell> rooms, Set<Cell> air, Set<Cell> stood) {
        List<Cell> path = c.path();
        List<Dial> found = new ArrayList<>();
        for (int i = path.size() - 2; i >= 1 && found.size() < Gate.DIALS; i--) {
            Cell p = path.get(i);
            if (rooms.contains(p)) continue;
            Cell hang = new Cell(p.x(), p.y() + 1, p.z());
            for (int[] s : SIDES) {
                if (found.size() == Gate.DIALS) break;
                if (!air.contains(new Cell(hang.x() + s[0], hang.y(), hang.z() + s[1]))) {
                    found.add(new Dial(hang, -s[0], -s[1]));
                }
            }
        }
        if (from != null) {
            Cell first = path.get(0);   // in the far wall of the room the passage leaves
            for (int side : new int[] {-1, 1}) {
                if (found.size() == Gate.DIALS) break;
                Cell hang = new Cell(first.x() + side, first.y() + 1, from.max().z());
                if (!from.contains(hang) || stood.contains(new Cell(hang.x(), from.min().y(), hang.z()))
                        || air.contains(new Cell(hang.x(), hang.y(), hang.z() + 1))) continue;
                found.add(new Dial(hang, 0, -1));
            }
        }
        Collections.reverse(found);
        return found;
    }

    /**
     * Three signs in a row on a wall of the threshold, in the order they read from left to right: a side wall first
     * (which one by the seed), then the wall behind the entrance; at eye height, else a block higher. Never over
     * something standing on the floor, in the way back's ladder, over the entrance or beside it on the wall behind.
     */
    private static List<Dial> clue(Box tb, long seed, int site, Cell entrance, Optional<Shortcut> way, Set<Cell> air,
                                   Set<Cell> stood) {
        boolean westFirst = roll(seed, site, 0, WALL) < 0.5;
        for (int y = tb.min().y() + 1; y <= Math.min(tb.min().y() + 2, tb.max().y()); y++) {
            List<Dial> west = new ArrayList<>(), east = new ArrayList<>(), north = new ArrayList<>();
            for (int z = tb.max().z(); z >= tb.min().z(); z--) west.add(new Dial(new Cell(tb.min().x(), y, z), 1, 0));
            for (int z = tb.min().z(); z <= tb.max().z(); z++) east.add(new Dial(new Cell(tb.max().x(), y, z), -1, 0));
            for (int x = tb.min().x(); x <= tb.max().x(); x++) north.add(new Dial(new Cell(x, y, tb.min().z()), 0, 1));
            for (List<Dial> wall : westFirst ? List.of(west, east, north) : List.of(east, west, north)) {
                for (int i = 0; i + Gate.DIALS <= wall.size(); i++) {
                    List<Dial> run = wall.subList(i, i + Gate.DIALS);
                    if (run.stream().allMatch(s -> hangs(s, tb, entrance, way, air, stood))) return List.copyOf(run);
                }
            }
        }
        return List.of();
    }

    /** True when a sign of the clue can hang at {@code s} on a wall of the threshold {@code tb}. */
    private static boolean hangs(Dial s, Box tb, Cell entrance, Optional<Shortcut> way, Set<Cell> air, Set<Cell> stood) {
        Cell at = s.at();
        if (air.contains(s.wall()) || stood.contains(new Cell(at.x(), tb.min().y(), at.z()))) return false;
        if (at.x() == entrance.x() && at.z() == entrance.z()) return false;
        if (s.dz() != 0 && Math.abs(at.x() - entrance.x()) <= 1) return false;   // the way in is behind the entrance
        return way.isEmpty() || at.x() != way.get().hatch().x() || at.z() != way.get().hatch().z();
    }

    /**
     * True when a niche or dispenser can cut into {@code c}: a wall cell of passage {@code k} only, no room's, no other
     * passage's, nobody's air, not already cut.
     */
    private static boolean cuts(Cell c, int k, Set<Cell> rooms, List<Set<Cell>> rings, Set<Cell> air, Set<Cell> taken) {
        if (taken.contains(c) || air.contains(c) || rooms.contains(c) || !rings.get(k).contains(c)) return false;
        for (int j = 0; j < rings.size(); j++) if (j != k && rings.get(j).contains(c)) return false;
        return true;
    }

    /** A box and its walls, floor and ceiling. */
    private static void shell(Set<Cell> out, Box b) {
        for (int x = b.min().x() - 1; x <= b.max().x() + 1; x++) {
            for (int y = b.min().y() - 1; y <= b.max().y() + 1; y++) {
                for (int z = b.min().z() - 1; z <= b.max().z() + 1; z++) out.add(new Cell(x, y, z));
            }
        }
    }

    /** A passage cell's air and the ring of wall, floor and ceiling round it (a stair's ceiling one higher). */
    private static void ring(Set<Cell> out, Cell p) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int y = p.y() - 1; y <= p.y() + 3; y++) out.add(new Cell(p.x() + dx, y, p.z() + dz));
            }
        }
    }

    /**
     * The way back, if the delve goes deeper than its threshold and there is headroom over it: up from a corner of the
     * deepest room, over everything, down to a corner of the threshold.
     */
    static Optional<Shortcut> shortcut(Delve d, List<Box> boxes, List<Corridor> corridors, List<Thing> things,
                                       Cell entrance, Set<Cell> solid) {
        Optional<Delve.Room> threshold = d.rooms(Delve.Room.Kind.THRESHOLD).stream().findFirst();
        Optional<Delve.Room> deepest = d.rooms().stream().max((a, b) -> Integer.compare(a.depth(), b.depth()));
        if (threshold.isEmpty() || deepest.isEmpty() || deepest.get().depth() == 0) return Optional.empty();
        Box tb = box(boxes, threshold.get().id()), db = box(boxes, deepest.get().id());
        if (tb == null || db == null) return Optional.empty();
        int high = 0;
        for (Cell c : solid) high = Math.max(high, c.y());
        int top = high + 2;
        if (top + 2 > DelveLayout.HEIGHT - 1) return Optional.empty();
        Set<Cell> busy = new HashSet<>(List.of(entrance));
        things.forEach(t -> busy.add(t.at()));
        for (Corridor c : corridors) {
            for (Cell end : List.of(c.path().get(0), c.path().get(c.path().size() - 1))) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) busy.add(new Cell(end.x() + dx, end.y(), end.z() + dz));
                }
            }
        }
        Optional<int[]> foot = corner(db, busy, db.max().z(), entrance);
        Optional<int[]> hatch = corner(tb, busy, tb.min().z() + 1, entrance);
        if (foot.isEmpty() || hatch.isEmpty()) return Optional.empty();
        Cell f = new Cell(foot.get()[0], db.min().y(), foot.get()[1]);
        Cell h = new Cell(hatch.get()[0], tb.max().y() + 1, hatch.get()[1]);
        List<Cell> run = new ArrayList<>();
        int x = f.x(), z = f.z();
        run.add(new Cell(x, top, z));
        while (z != h.z()) {
            z += Integer.signum(h.z() - z);
            run.add(new Cell(x, top, z));
        }
        while (x != h.x()) {
            x += Integer.signum(h.x() - x);
            run.add(new Cell(x, top, z));
        }
        return Optional.of(new Shortcut(f, foot.get()[2], top, run, h, hatch.get()[2]));
    }

    /** A floor corner of a box against a side wall (x, z, the wall's side), near {@code wantZ}, clear of {@code busy}. */
    private static Optional<int[]> corner(Box b, Set<Cell> busy, int wantZ, Cell entrance) {
        int[][] tries = {{b.max().x(), 1}, {b.min().x(), -1}};
        for (int dz = 0; dz <= b.max().z() - b.min().z(); dz++) {
            for (int sign : new int[] {-1, 1}) {
                int z = wantZ + sign * dz;
                if (z < b.min().z() || z > b.max().z()) continue;
                for (int[] t : tries) {
                    Cell c = new Cell(t[0], b.min().y(), z);
                    if (busy.contains(c) || (c.x() == entrance.x() && Math.abs(c.z() - entrance.z()) <= 1)) continue;
                    return Optional.of(new int[] {t[0], z, t[1]});
                }
            }
        }
        return Optional.empty();
    }

    private static Box box(List<Box> boxes, int room) {
        return boxes.stream().filter(b -> b.room() == room).findFirst().orElse(null);
    }

    private static double roll(long seed, int site, int subject, int what) {
        return Math.floorMod(Dice.hash(seed, site, subject, SALT + what), 10_000L) / 10_000.0;
    }
}
