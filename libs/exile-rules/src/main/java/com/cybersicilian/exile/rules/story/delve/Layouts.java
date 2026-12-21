package com.cybersicilian.exile.rules.story.delve;

import com.cybersicilian.exile.rules.realm.calc.Dice;
import com.cybersicilian.exile.rules.story.delve.Delve.Content;
import com.cybersicilian.exile.rules.story.delve.Delve.Passage;
import com.cybersicilian.exile.rules.story.delve.Delve.Room;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Box;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Cell;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Corridor;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Thing;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Lays a {@link Delve} out in block space (docs/emergent-dungeons.md § Calls 2, "quasi procedurally generated"): the
 * plan fixes the rooms, what they hold and how they join; this gives each room a box of air, each passage a walkable
 * corridor and each content a floor cell, seeded by the world seed and the site, so one world always lays one site the
 * same way and no two worlds need agree.
 *
 * <p>The rooms keep the plan's tree: depth runs inward along +z in bands, one band a depth, with a corridor band
 * between each pair; siblings spread across x, each subtree in its own slot, so no two boxes share more than a wall.
 * The threshold lies at the low-z edge, centred in x. A corridor leaves its outer room through the far (+z) wall, runs
 * to the middle of the corridor band, across to the inner room's column and in through its near wall, taking any
 * stair in that last run, so every corridor cell lies clear of every room's walls but its own two.
 *
 * <p>The shell biases the look and nothing else: keeps and villages have wide halls, a crypt's long narrow rooms step
 * down as they go in, a barrow is low, a den is big and uneven, a tower's rooms climb. Sizes shrink until the delve
 * fits its plot; nothing is ever left out. Pure: no shared state, only {@link Dice} hashes of the seed.
 */
public final class Layouts {
    /** Interior sizes, width (x) by height (y) by length (z), by {@link Room.Size}. */
    private static final int[][] SIZES = {{5, 4, 5}, {7, 5, 9}, {11, 6, 13}};
    /** How far every box keeps from the plot's sides, so its walls lie inside the plot too. */
    public static final int MARGIN = 2;
    /** The lowest box floor: {@code min.y} of the lowest room. */
    public static final int FLOOR = 2;
    /** The narrowest a room ever gets, any side. */
    public static final int MIN_SIDE = 3;
    /** The fewest blocks between one depth's rooms and the next: a wall, the corridor band and a wall. */
    public static final int MIN_GAP = 4;
    private static final int MAX_SHRINK = 16;
    /** The most extra length a passage between depths takes, before shrinking: room for niches and traps. */
    private static final int PASSAGE = 8;
    private static final int SALT = 0x0DE1;
    private static final int W = 1, H = 2, L = 3, Y = 4, Z = 5, X = 6, GAP = 7, LEFT = 8, SIB = 9, W2 = 10, L2 = 11;

    private Layouts() {
    }

    /** The delve laid out in its plot; the same delve and world seed always give an equal layout. */
    public static DelveLayout lay(Delve d, long worldSeed) {
        return lay(d, worldSeed, List.of(), 0, Set.of());
    }

    /**
     * The delve laid out in its plot with matching hand-drawn set pieces spliced into its rooms (#3241), seeded by
     * {@code (worldSeed, site, depth)} and filtered by {@code activeOmens}.
     */
    public static DelveLayout lay(Delve d, long worldSeed, List<SetPiece> library, int depth, Set<String> activeOmens) {
        long seed = Dice.hash(worldSeed, d.site().id().v(), d.rooms().size(), SALT);
        for (int shrink = 0; shrink <= MAX_SHRINK; shrink++) {
            Optional<DelveLayout> l = new Draft(d, seed, shrink).build();
            if (l.isPresent()) {
                DelveLayout base = l.get();
                List<SetPiece.Placement> pieces = SetPieces.match(d, base.rooms(), library, worldSeed, depth, activeOmens);
                if (pieces.isEmpty()) return base;
                List<Thing> things = SetPieces.anchorContents(d, base, pieces);
                Halls.Dress halls = Halls.dress(d, seed, base.rooms(), base.corridors(), things, base.entrance());
                return new DelveLayout(base.site(), base.entrance(), base.rooms(), base.corridors(),
                        things, halls, pieces);
            }
        }
        throw new IllegalStateException("a delve too big for its plot: " + d.site() + ", " + d.rooms().size()
                + " rooms");
    }

    /** One try at a layout, its rooms {@code shrink} blocks smaller a side than they would like. */
    private static final class Draft {
        final Delve d;
        final long seed;
        final int shrink, n;
        final Map<Integer, Integer> pos = new HashMap<>();
        final int[] w, h, len, depth, parent, x0, y0, z0, slot;
        final List<List<Integer>> kids = new ArrayList<>();
        final int maxDepth;
        int[] levelY, levelEnd;

        Draft(Delve d, long seed, int shrink) {
            this.d = d;
            this.seed = seed;
            this.shrink = shrink;
            this.n = d.rooms().size();
            w = new int[n];
            h = new int[n];
            len = new int[n];
            depth = new int[n];
            parent = new int[n];
            x0 = new int[n];
            y0 = new int[n];
            z0 = new int[n];
            slot = new int[n];
            for (int i = 0; i < n; i++) {
                pos.put(d.rooms().get(i).id(), i);
                kids.add(new ArrayList<>());
                parent[i] = -1;
            }
            for (Passage p : d.passages()) {
                int a = at(p.from()), b = at(p.to());
                parent[b] = a;
                kids.get(a).add(b);
            }
            int deepest = 0;
            for (int i = 0; i < n; i++) {
                depth[i] = d.rooms().get(i).depth();
                deepest = Math.max(deepest, depth[i]);
            }
            maxDepth = deepest;
            for (int i = 0; i < n; i++) size(i);
        }

        int at(int roomId) {
            Integer i = pos.get(roomId);
            if (i == null) throw new IllegalArgumentException("no room " + roomId + " in " + d.site());
            return i;
        }

        int jit(int subject, int attr, int lo, int hi) {
            return lo + (int) Math.floorMod(Dice.hash(seed, subject, attr, SALT), (long) (hi - lo + 1));
        }

        /** A room's interior by its size and the shell's bias, with the seed's jitter, shrunk, floored. */
        void size(int i) {
            Room r = d.rooms().get(i);
            int id = r.id();
            int[] base = SIZES[r.size().ordinal()];
            int rw = base[0] + jit(id, W, -1, 1), rh = base[1] + jit(id, H, 0, 1), rl = base[2] + jit(id, L, -2, 2);
            switch (d.shell()) {
                case KEEP, VILLAGE -> {
                    rw += 3;
                    rl -= 1;
                }
                case CRYPT -> {
                    rw -= 2;
                    rl += 4;
                }
                case BARROW -> {
                    rw += 1;
                    rh = MIN_SIDE;
                }
                case DEN -> {
                    rw += 1 + jit(id, W2, 0, 3);
                    rl += 1 + jit(id, L2, 0, 3);
                    rh += 1;
                }
                case TOWER -> rl = rw;
                default -> {
                }
            }
            rw = Math.max(MIN_SIDE, rw - shrink);
            rl = Math.max(MIN_SIDE, rl - shrink);
            rh = Math.max(MIN_SIDE, rh - shrink / 3);
            // floor enough for every content, the doors and the entrance, each on a cell of its own
            int need = r.contents().size() + kids.get(i).size() + 2;
            while (rw * rl < need) rl++;
            w[i] = rw;
            h[i] = rh;
            len[i] = rl;
        }

        Optional<DelveLayout> build() {
            if (n == 0) throw new IllegalArgumentException("a delve with no rooms: " + d.site());
            if (!levels() || !lanes()) return Optional.empty();
            List<Box> boxes = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                boxes.add(new Box(d.rooms().get(i).id(), new Cell(x0[i], y0[i], z0[i]),
                        new Cell(x0[i] + w[i] - 1, y0[i] + h[i] - 1, z0[i] + len[i] - 1)));
            }
            List<Set<Cell>> reserved = new ArrayList<>();
            for (int i = 0; i < n; i++) reserved.add(new HashSet<>());
            List<Corridor> corridors = new ArrayList<>();
            for (Passage p : d.passages()) corridors.add(corridor(p, boxes, reserved));
            int threshold = threshold();
            Box tb = boxes.get(threshold);
            Cell entrance = new Cell(mid(tb.min().x(), tb.max().x()), tb.min().y(), tb.min().z());
            reserved.get(threshold).add(entrance);
            List<Thing> things = new ArrayList<>();
            for (int i = 0; i < n; i++) things.addAll(things(i, boxes.get(i), reserved.get(i)));
            Halls.Dress halls = Halls.dress(d, seed, boxes, corridors, things, entrance);
            return Optional.of(new DelveLayout(d.site(), entrance, boxes, corridors, things, halls));
        }

        int threshold() {
            for (int i = 0; i < n; i++) if (d.rooms().get(i).kind() == Room.Kind.THRESHOLD) return i;
            return 0;
        }

        /** Each depth's floor height and its band along z; false when they overrun the plot. */
        boolean levels() {
            levelY = new int[maxDepth + 1];
            levelEnd = new int[maxDepth + 1];
            int step = Math.max(1, 3 - shrink / 4);
            for (int dp = 0; dp <= maxDepth; dp++) {
                levelY[dp] = switch (d.shell()) {
                    case CRYPT -> FLOOR + (maxDepth - dp) * step;
                    case TOWER -> FLOOR + dp * step;
                    case DEN -> FLOOR + jit(-1 - dp, Y, 0, 2);
                    default -> FLOOR;
                };
            }
            int start = MARGIN + jit(-1, Z, 0, 1);
            for (int dp = 0; dp <= maxDepth; dp++) {
                int end = start;
                for (int i = 0; i < n; i++) {
                    if (depth[i] != dp) continue;
                    y0[i] = levelY[dp];
                    z0[i] = start + jit(d.rooms().get(i).id(), Z, 0, 1);
                    end = Math.max(end, z0[i] + len[i] - 1);
                    if (y0[i] + h[i] - 1 > DelveLayout.HEIGHT - 1 - MARGIN) return false;
                }
                levelEnd[dp] = end;
                if (end > DelveLayout.PLOT - 1 - MARGIN) return false;
                if (dp < maxDepth) {
                    // the last run of a corridor (the band's far half) holds its stair: one block of z a block of y
                    int climb = Math.abs(levelY[dp + 1] - levelY[dp]);
                    // a catacomb passage between depths, longer in some places than others (Halls lines it)
                    int reach = Math.max(1, PASSAGE - shrink);
                    start = end + Math.max(MIN_GAP, climb + 3) + jit(-1 - dp, GAP, 0, reach);
                }
            }
            return true;
        }

        /** Each room's x: a slot per subtree, siblings side by side; false when the widest band overruns. */
        boolean lanes() {
            int sib = 2 + jit(-1, SIB, 0, 1);
            for (int dp = maxDepth; dp >= 0; dp--) {
                for (int i = 0; i < n; i++) {
                    if (depth[i] != dp) continue;
                    slot[i] = Math.max(w[i], span(kids.get(i), sib));
                }
            }
            List<Integer> roots = new ArrayList<>();
            for (int i = 0; i < n; i++) if (parent[i] < 0) roots.add(i);
            int total = span(roots, sib), room = DelveLayout.PLOT - 2 * MARGIN;
            if (total > room) return false;
            int left = MARGIN + (room - total) / 2 + jit(-1, LEFT, -2, 2);
            left = Math.max(MARGIN, Math.min(DelveLayout.PLOT - MARGIN - total, left));
            place(roots, left, total, sib);
            return true;
        }

        int span(List<Integer> rooms, int sib) {
            int s = 0;
            for (int c : rooms) s += slot[c];
            return rooms.isEmpty() ? 0 : s + sib * (rooms.size() - 1);
        }

        void place(List<Integer> rooms, int left, int width, int sib) {
            int cursor = left + (width - span(rooms, sib)) / 2;
            for (int c : rooms) {
                int slack = slot[c] - w[c];
                x0[c] = cursor + Math.max(0, Math.min(slack, slack / 2 + jit(d.rooms().get(c).id(), X, -1, 1)));
                place(kids.get(c), cursor, slot[c], sib);
                cursor += slot[c] + sib;
            }
        }

        /**
         * The way from an outer room to an inner one: out through the outer's far wall in its own column, along the
         * middle of the band, and in through the inner's near wall in its column, stairs in that last run.
         */
        Corridor corridor(Passage p, List<Box> boxes, List<Set<Cell>> reserved) {
            int a = at(p.from()), b = at(p.to());
            if (depth[b] != depth[a] + 1) {
                throw new IllegalArgumentException("a passage that skips a depth: " + p + " in " + d.site());
            }
            Box out = boxes.get(a), in = boxes.get(b);
            int x2 = mid(in.min().x(), in.max().x());
            int x1 = Math.max(out.min().x() + 1, Math.min(out.max().x() - 1, x2));
            int y1 = out.min().y(), y2 = in.min().y();
            int z1 = out.max().z() + 1, zm = levelEnd[depth[a]] + 2, z2 = in.min().z() - 1;
            List<Cell> path = new ArrayList<>();
            for (int z = z1; z <= zm; z++) path.add(new Cell(x1, y1, z));
            for (int x = x1; x != x2; ) {
                x += Integer.signum(x2 - x);
                path.add(new Cell(x, y1, zm));
            }
            int y = y1;
            for (int z = zm + 1; z <= z2; z++) {
                y += Integer.signum(y2 - y);
                path.add(new Cell(x2, y, z));
            }
            reserved.get(a).add(new Cell(x1, y1, out.max().z()));
            reserved.get(b).add(new Cell(x2, y2, in.min().z()));
            return new Corridor(p.from(), p.to(), path);
        }

        /** Where each content of a room stands: the telling on the far wall, graves along the side walls, a lair in
         * the far half, heirlooms along the far wall, scars in the middle. */
        List<Thing> things(int i, Box b, Set<Cell> taken) {
            Room r = d.rooms().get(i);
            int cx = mid(b.min().x(), b.max().x()), y = b.min().y();
            int midZ = mid(b.min().z(), b.max().z()), lz = b.max().z() - b.min().z() + 1;
            int graves = 0, lost = 0, scars = 0;
            List<Thing> out = new ArrayList<>();
            for (int k = 0; k < r.contents().size(); k++) {
                Content c = r.contents().get(k);
                Cell at = switch (c) {
                    case Content.Telling t -> free(b, new Cell(cx, y, b.max().z()), taken, 1, 4);
                    case Content.Lair l -> free(b, new Cell(cx, y, b.min().z() + (3 * lz) / 4), taken, 1, 1);
                    case Content.Grave g -> {
                        int no = graves++;
                        int x = no % 2 == 0 ? b.min().x() : b.max().x();
                        yield free(b, new Cell(x, y, Math.min(b.max().z(), b.min().z() + 1 + (no / 2) * 2)), taken, 4, 1);
                    }
                    case Content.Lost l -> free(b, new Cell(cx + spread(lost++), y, b.max().z() - 1), taken, 1, 4);
                    case Content.Scar s -> free(b, new Cell(cx + spread(scars++), y, midZ), taken, 1, 1);
                };
                taken.add(at);
                out.add(new Thing(r.id(), k, at));
            }
            return out;
        }
    }

    /** 0, -2, 2, -4, 4, ...: things of one kind spaced out about a line. */
    static int spread(int no) {
        return (no % 2 == 0 ? 1 : -1) * ((no + 1) / 2) * 2;
    }

    static int mid(int lo, int hi) {
        return (lo + hi) / 2;
    }

    /** The free floor cell of a box nearest the wanted one, distance weighted by axis; ties go to low x, then low z. */
    static Cell free(Box b, Cell want, Set<Cell> taken, int wx, int wz) {
        Cell best = null;
        int bestD = Integer.MAX_VALUE;
        for (int x = b.min().x(); x <= b.max().x(); x++) {
            for (int z = b.min().z(); z <= b.max().z(); z++) {
                Cell c = new Cell(x, b.min().y(), z);
                if (taken.contains(c)) continue;
                int dist = wx * Math.abs(x - want.x()) + wz * Math.abs(z - want.z());
                if (dist < bestD) {
                    best = c;
                    bestD = dist;
                }
            }
        }
        if (best == null) throw new IllegalStateException("no floor left in room " + b.room());
        return best;
    }
}
