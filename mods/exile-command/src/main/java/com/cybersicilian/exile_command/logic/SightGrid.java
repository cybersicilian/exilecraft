package com.cybersicilian.exile_command.logic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What a post can see, as a square grid of ground cells round it: each cell is unknown, seen or hidden, with the
 * height of its top. Cells outside the post's range are hidden for good; the rest are tested a few at a time,
 * nearest first and then round and round, so the picture clears from the post outwards and stays current. Plain
 * numbers: the client fills in heights and sight tests, and draws the hidden cells.
 */
public final class SightGrid {
    public static final byte UNKNOWN = 0, SEEN = 1, HIDDEN = 2;

    public final int cell;
    public final int size;
    public final int originX, originZ;
    private final int[] top;
    private final byte[] state;
    private final int[] order;
    private int cursor;

    /** A grid of {@code cell}-block cells covering {@code radius} blocks round (cx, cz). */
    public SightGrid(int cx, int cz, int radius, int cell) {
        this.cell = cell;
        int half = (radius + cell - 1) / cell;
        this.size = half * 2 + 1;
        this.originX = cx - half * cell - cell / 2;
        this.originZ = cz - half * cell - cell / 2;
        this.top = new int[size * size];
        this.state = new byte[size * size];
        List<Integer> inRange = new ArrayList<>();
        double r2 = (double) radius * radius;
        for (int i = 0; i < size * size; i++) {
            double dx = centreX(i) - cx, dz = centreZ(i) - cz;
            if (dx * dx + dz * dz <= r2) inRange.add(i);
            else state[i] = HIDDEN;
        }
        inRange.sort(Comparator.comparingDouble(i -> Math.pow(centreX(i) - cx, 2) + Math.pow(centreZ(i) - cz, 2)));
        this.order = inRange.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Grid column of cell i. */
    public int gx(int i) {
        return i % size;
    }

    /** Grid row of cell i. */
    public int gz(int i) {
        return i / size;
    }

    public int index(int gx, int gz) {
        return gx < 0 || gz < 0 || gx >= size || gz >= size ? -1 : gz * size + gx;
    }

    /** The cell holding world column (x, z), or -1 outside the grid. */
    public int cellAt(int x, int z) {
        return index(Math.floorDiv(x - originX, cell), Math.floorDiv(z - originZ, cell));
    }

    public int minX(int i) {
        return originX + (i % size) * cell;
    }

    public int minZ(int i) {
        return originZ + (i / size) * cell;
    }

    public double centreX(int i) {
        return minX(i) + cell / 2.0;
    }

    public double centreZ(int i) {
        return minZ(i) + cell / 2.0;
    }

    /** The neighbour of cell i one step along (dx, dz), or -1 at the grid's edge. */
    public int neighbour(int i, int dx, int dz) {
        return index(i % size + dx, i / size + dz);
    }

    public byte state(int i) {
        return state[i];
    }

    /** Sets a cell's state; true when it changed. */
    public boolean set(int i, byte s) {
        if (state[i] == s) return false;
        state[i] = s;
        return true;
    }

    public int top(int i) {
        return top[i];
    }

    public void setTop(int i, int y) {
        top[i] = y;
    }

    /**
     * The cover's height at grid corner (gx, gz), the corner shared by cells (gx-1..gx, gz-1..gz): the highest top among
     * the covered ones of those cells (hidden, or not yet tested) whose top is above {@code floor} (land that has
     * loaded), else {@code floor}. Caps draped on these corners join into one sheet over hidden ground, with no steps or
     * seams between cells (#523).
     */
    public int cornerTop(int gx, int gz, int floor) {
        int y = floor;
        for (int dz = -1; dz <= 0; dz++) {
            for (int dx = -1; dx <= 0; dx++) {
                int i = index(gx + dx, gz + dz);
                if (i >= 0 && state[i] != SEEN && top[i] > floor) y = Math.max(y, top[i]);
            }
        }
        return y;
    }

    /** Whether world column (x, z) lies in a seen cell. */
    public boolean seenAt(int x, int z) {
        int i = cellAt(x, z);
        return i >= 0 && state[i] == SEEN;
    }

    /** The next {@code budget} in-range cells to test, nearest first on the first pass, then round again. */
    public int[] next(int budget) {
        int n = Math.min(budget, order.length);
        int[] out = new int[n];
        for (int k = 0; k < n; k++) {
            out[k] = order[cursor];
            cursor = (cursor + 1) % order.length;
        }
        return out;
    }

    /** Cells tested per full pass. */
    public int inRange() {
        return order.length;
    }
}
