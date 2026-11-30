package com.cybersicilian.exile_command.logic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Where a group sent to one point stands: a square block of slots grown ring by ring around the point, nearest
 * first, so a few units bunch close and a crowd spreads into a square. Units take slots in reading order
 * (north to south, then west to east) on both sides, which keeps their paths from crossing much.
 * The idea of a spiralled square and matched ordering is from Reign of Nether's move formations; this is our own code.
 */
public final class Formation {
    private Formation() {
    }

    /** {@code n} slot offsets {dx, dz} in blocks, {@code spacing} apart, the first at the point itself. */
    public static List<int[]> slots(int n, int spacing) {
        List<int[]> out = new ArrayList<>(Math.max(n, 0));
        for (int ring = 0; out.size() < n; ring++) {
            List<int[]> cells = new ArrayList<>();
            for (int x = -ring; x <= ring; x++) {
                for (int z = -ring; z <= ring; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) == ring) cells.add(new int[] {x, z});
                }
            }
            cells.sort(Comparator.comparingInt((int[] c) -> c[0] * c[0] + c[1] * c[1])
                    .thenComparingDouble(c -> Math.atan2(c[1], c[0])));
            for (int[] c : cells) {
                if (out.size() == n) break;
                out.add(new int[] {c[0] * spacing, c[1] * spacing});
            }
        }
        return out;
    }

    /**
     * Matches units (x, z positions) to slots of the same count: returns, for each unit, the index of its slot.
     * Both are taken in reading order (z, then x).
     */
    public static int[] assign(List<double[]> units, List<int[]> slots) {
        if (units.size() != slots.size()) throw new IllegalArgumentException("one slot per unit");
        Integer[] u = order(units.size(), i -> units.get(i)[1], i -> units.get(i)[0]);
        Integer[] s = order(slots.size(), i -> slots.get(i)[1], i -> slots.get(i)[0]);
        int[] result = new int[units.size()];
        for (int k = 0; k < u.length; k++) result[u[k]] = s[k];
        return result;
    }

    private static Integer[] order(int n, java.util.function.IntToDoubleFunction z, java.util.function.IntToDoubleFunction x) {
        Integer[] idx = new Integer[n];
        for (int i = 0; i < n; i++) idx[i] = i;
        java.util.Arrays.sort(idx, Comparator.comparingDouble((Integer i) -> z.applyAsDouble(i))
                .thenComparingDouble(i -> x.applyAsDouble(i)));
        return idx;
    }
}
