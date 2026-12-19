package com.cybersicilian.exile_core.world.footing;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * Whether people can walk a structure safely (Ian, 2026-12-19: "we also need to make sure we're using railings, etc.,
 * and have clearance for staircases, etc. in rooms and structures"; docs/footing.md, #3631). Plain Java over a grid of
 * {@link Cell} kinds, so the same rules run in the placement stage ({@code FootingStage}), in tests, and offline over
 * the templates ({@code tools/structures/footing_check.py} keeps these rules in Python; change both together).
 *
 * <ol>
 *   <li><b>Headroom.</b> A flight of stairs (bottom-half stairs climbing one way, a standing place at its foot and at
 *   its head) has two clear cells over every step. A floor, ceiling or slab cutting into the run is cleared
 *   ({@link #clears}); a stair, rail or block with contents in the way is only reported.</li>
 *   <li><b>Railings.</b> A place people can reach (walking in from the land or a door, up stairs, slabs and ladders;
 *   a full block is not climbed, so a wall's top or a stack of hay is not a walk) that stands beside a drop of two blocks or more gets a rail on that side ({@link #rails}), unless the
 *   drop is the head of a stair or ladder going down, or water. A step's open side is railed the same way, in the
 *   cell over the step. Only an empty cell takes a rail; a rail is thin, so a walkway or stair keeps its width.</li>
 *   <li><b>Reported only</b>: a ladder whose top runs into a ceiling, and a door walled up on either face.</li>
 * </ol>
 */
public final class Footing {
    /** What a cell is to someone walking. */
    public enum Cell {
        /** Nothing placed: outside the building, the world's own. */
        VOID,
        AIR,
        /** No collision: a torch, carpet, flower, button. */
        PASS,
        /** A full block: a wall or floor. */
        SOLID,
        /** A bottom slab: stood on, and a ceiling too low to walk under. */
        LOW,
        /** A top slab or upside-down stair: a floor to stand on. */
        HIGH,
        /** A bottom-half stair (its facing is kept apart): a step. */
        STAIR,
        LADDER,
        DOOR,
        /** A fence, wall, pane, bars or rail: already a guard. */
        GUARD,
        /** A trapdoor: a hatch is opened, a railing is a guard. */
        HATCH,
        FLUID,
        /** Something with collision that must not be cleared: a block with contents, furniture. */
        KEEP,
        /** The land: soil, sand, gravel, a path. People walk in from it. */
        GROUND;

        boolean free() {
            return this == AIR || this == PASS || this == VOID || this == DOOR || this == LADDER || this == HATCH;
        }

        boolean floor() {
            return this == SOLID || this == HIGH || this == STAIR || this == LOW || this == KEEP || this == GROUND;
        }

        boolean clearable() {
            return this == SOLID || this == LOW || this == HIGH;
        }

        boolean open() {
            return this == AIR || this == PASS || this == VOID;
        }
    }

    /** Horizontal steps: east, south, west, north (facing 0..3 in this order). */
    public static final int[][] SIDES = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};

    public enum Problem { HEADROOM, UNRAILED, LADDER_TOP, DOOR_BLOCKED }

    /** A problem at a cell; {@code fixed} when the plan below mends it. */
    public record Finding(Problem problem, int x, int y, int z, boolean fixed) {
    }

    /** A rail to stand at a cell, railed on the sides set ({@link #SIDES} order). */
    public record Rail(int x, int y, int z, boolean[] sides) {
    }

    /** What to change and what was found. */
    public record Plan(List<int[]> clears, List<Rail> rails, List<Finding> findings) {
        public long count(Problem p, boolean fixed) {
            return findings.stream().filter(f -> f.problem() == p && f.fixed() == fixed).count();
        }
    }

    private final int w, h, d;
    private final Cell[] cells;
    /** A stair's facing (its high side), {@link #SIDES} order; -1 elsewhere. */
    private final byte[] facing;

    public Footing(int w, int h, int d) {
        this.w = w;
        this.h = h;
        this.d = d;
        this.cells = new Cell[w * h * d];
        java.util.Arrays.fill(cells, Cell.VOID);
        this.facing = new byte[w * h * d];
        java.util.Arrays.fill(facing, (byte) -1);
    }

    public void set(int x, int y, int z, Cell c, int face) {
        int i = index(x, y, z);
        cells[i] = c;
        facing[i] = (byte) face;
    }

    public Cell at(int x, int y, int z) {
        return x < 0 || y < 0 || z < 0 || x >= w || y >= h || z >= d ? Cell.VOID : cells[index(x, y, z)];
    }

    private int face(int x, int y, int z) {
        return facing[index(x, y, z)];
    }

    private int index(int x, int y, int z) {
        return (y * d + z) * w + x;
    }

    private boolean in(int x, int y, int z) {
        return x >= 0 && y >= 0 && z >= 0 && x < w && y < h && z < d;
    }

    /** Someone can stand with their feet here: open feet and head over a floor. */
    boolean stands(int x, int y, int z) {
        Cell feet = at(x, y, z);
        boolean feetOk = feet == Cell.AIR || feet == Cell.PASS || feet == Cell.DOOR || feet == Cell.LADDER;
        return in(x, y, z) && feetOk && at(x, y + 1, z).free() && (at(x, y - 1, z).floor() || feet == Cell.LADDER);
    }

    /** Runs every rule; the plan is applied by the caller (clear first, then rail). */
    public Plan plan(boolean fix) {
        List<int[]> clears = new ArrayList<>();
        List<Finding> findings = new ArrayList<>();
        headroom(fix, clears, findings);
        for (int[] c : clears) set(c[0], c[1], c[2], Cell.AIR, -1);   // the rails read the opened stairwell
        List<Rail> rails = new ArrayList<>();
        railings(fix, rails, findings);
        ladders(findings);
        doors(findings);
        return new Plan(clears, rails, findings);
    }

    // ---- Headroom ----

    private void headroom(boolean fix, List<int[]> clears, List<Finding> findings) {
        BitSet seen = new BitSet(cells.length);
        for (int y = 0; y < h; y++) for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) {
            int i = index(x, y, z);
            if (cells[i] != Cell.STAIR || seen.get(i)) continue;
            List<int[]> flight = flight(x, y, z, seen);
            if (flight == null) continue;
            for (int[] s : flight) {
                for (int up = 1; up <= 2; up++) {
                    Cell c = at(s[0], s[1] + up, s[2]);
                    if (c.free()) continue;
                    boolean mend = fix && c.clearable();
                    findings.add(new Finding(Problem.HEADROOM, s[0], s[1] + up, s[2], mend));
                    if (mend) clears.add(new int[]{s[0], s[1] + up, s[2]});
                }
            }
        }
    }

    /**
     * The steps of the flight through the stair at x, y, z, foot first, when it has a standing place at both ends;
     * null for a stair that is not walked (a roof's course, a lone seat). Marks every step it reads.
     */
    private List<int[]> flight(int x, int y, int z, BitSet seen) {
        int f = face(x, y, z);
        if (f < 0) return null;
        int dx = SIDES[f][0], dz = SIDES[f][1];
        int bx = x, by = y, bz = z;
        while (at(bx - dx, by - 1, bz - dz) == Cell.STAIR && face(bx - dx, by - 1, bz - dz) == f) {
            bx -= dx;
            by--;
            bz -= dz;
        }
        List<int[]> steps = new ArrayList<>();
        int sx = bx, sy = by, sz = bz;
        while (at(sx, sy, sz) == Cell.STAIR && face(sx, sy, sz) == f) {
            seen.set(index(sx, sy, sz));
            steps.add(new int[]{sx, sy, sz});
            sx += dx;
            sy++;
            sz += dz;
        }
        int[] top = steps.get(steps.size() - 1);
        boolean foot = stands(bx - dx, by, bz - dz) || stands(bx - dx, by - 1, bz - dz);
        boolean head = at(top[0] + dx, top[1], top[2] + dz).floor() && at(top[0] + dx, top[1] + 1, top[2] + dz).open();
        return foot && head ? steps : null;
    }

    // ---- Railings ----

    private void railings(boolean fix, List<Rail> rails, List<Finding> findings) {
        BitSet reach = reach();
        for (int i = reach.nextSetBit(0); i >= 0; i = reach.nextSetBit(i + 1)) {
            int x = i % w, z = (i / w) % d, y = i / (w * d);
            if (at(x, y, z) == Cell.LADDER || at(x, y, z) == Cell.DOOR) continue;
            boolean[] sides = new boolean[4];
            boolean any = false;
            for (int s = 0; s < 4; s++) {
                if (drop(x + SIDES[s][0], y, z + SIDES[s][1])) sides[s] = any = true;
            }
            if (!any) continue;
            boolean mend = fix && at(x, y, z) == Cell.AIR;
            findings.add(new Finding(Problem.UNRAILED, x, y, z, mend));
            if (mend) rails.add(new Rail(x, y, z, sides));
        }
    }

    /** Whether stepping into x, y, z falls two blocks or more (not down a stair or ladder, not into water). */
    private boolean drop(int x, int y, int z) {
        if (!in(x, y, z) || !at(x, y, z).open()) return false;
        Cell under = at(x, y - 1, z);
        if (under == Cell.STAIR || under == Cell.LADDER || under == Cell.FLUID) return false;
        if (!in(x, y - 1, z)) return false;                     // the piece's own floor line: the world decides
        int fall = 0;
        for (int yy = y - 1; yy >= 0; yy--) {
            Cell c = at(x, yy, z);
            if (!c.open()) return c != Cell.FLUID && fall >= 2;
            fall++;
        }
        return fall >= 3;   // open to the piece's foot: the world's ground lies somewhere under it, so ask for more

    }

    /** The standing places reached from the land and the doors, by walking, stepping up stairs and slabs, and climbing. */
    private BitSet reach() {
        BitSet out = new BitSet(cells.length);
        java.util.ArrayDeque<int[]> queue = new java.util.ArrayDeque<>();
        for (int y = 0; y < h; y++) for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) {
            boolean land = at(x, y - 1, z) == Cell.GROUND;
            boolean door = at(x, y, z) == Cell.DOOR;
            if ((land || door) && stands(x, y, z) && !out.get(index(x, y, z))) {
                out.set(index(x, y, z));
                queue.add(new int[]{x, y, z});
            }
        }
        while (!queue.isEmpty()) {
            int[] p = queue.poll();
            for (int[] s : SIDES) {
                visit(p[0] + s[0], p[1] - 1, p[2] + s[1], out, queue);
                visit(p[0] + s[0], p[1], p[2] + s[1], out, queue);
                Cell step = at(p[0] + s[0], p[1], p[2] + s[1]);   // up only onto a stair or slab, or off a ladder
                if (step == Cell.STAIR || step == Cell.LOW || at(p[0], p[1], p[2]) == Cell.LADDER) {
                    visit(p[0] + s[0], p[1] + 1, p[2] + s[1], out, queue);
                }
            }
            if (at(p[0], p[1], p[2]) == Cell.LADDER || at(p[0], p[1] + 1, p[2]) == Cell.LADDER) visit(p[0], p[1] + 1, p[2], out, queue);
            if (at(p[0], p[1] - 1, p[2]) == Cell.LADDER) visit(p[0], p[1] - 1, p[2], out, queue);
        }
        return out;
    }

    private void visit(int x, int y, int z, BitSet out, java.util.ArrayDeque<int[]> queue) {
        if (!in(x, y, z) || out.get(index(x, y, z)) || !stands(x, y, z)) return;
        out.set(index(x, y, z));
        queue.add(new int[]{x, y, z});
    }

    // ---- Ladders and doors ----

    private void ladders(List<Finding> findings) {
        for (int y = 0; y < h; y++) for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) {
            if (at(x, y, z) != Cell.LADDER || at(x, y + 1, z) == Cell.LADDER) continue;
            Cell over = at(x, y + 1, z);
            if (!over.free() && over != Cell.GUARD) findings.add(new Finding(Problem.LADDER_TOP, x, y, z, false));
        }
    }

    private void doors(List<Finding> findings) {
        for (int y = 0; y < h; y++) for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) {
            if (at(x, y, z) != Cell.DOOR || at(x, y - 1, z) == Cell.DOOR || face(x, y, z) < 0) continue;
            int f = face(x, y, z);
            for (int way : new int[]{1, -1}) {
                int nx = x + SIDES[f][0] * way, nz = z + SIDES[f][1] * way;
                if (at(nx, y, nz) == Cell.SOLID || at(nx, y + 1, nz) == Cell.SOLID) {
                    findings.add(new Finding(Problem.DOOR_BLOCKED, x, y, z, false));
                    break;
                }
            }
        }
    }
}
