package com.cybersicilian.exile.rules.world;

import com.cybersicilian.exile.rules.world.WayOut.Land;
import java.util.Arrays;

/**
 * The earthworks round a footing that doesn't sit on the land (Ian, 2026-12-02). A building that takes its floor from
 * one column stands on a sheer pillar of foundation where the land falls away, and in a sheer-walled pit where it
 * rises. Graded, the land meets the footing's edge on a slope of a block for each block out, until it meets the
 * ground as it was:
 *
 * <ul>
 *   <li>a <b>bank</b> where the land is lower: its first ring level with the floor, a block lower each ring out;</li>
 *   <li>a <b>cutting</b> where the land is higher: its first ring a block over the floor, a block higher each ring
 *       out. Water is never cut, so no lake is let out.</li>
 * </ul>
 *
 * <p>So the grading follows the land's contours, short where the land is near the floor and long where it is far.
 * It measures true distance, so its corners round off, and neighbours differ by a block at most, so it can be walked.
 * Land between the bank and the cutting is left as it is, and nothing is graded past {@code reach}. Pure: the caller
 * reads the land and moves the earth.
 */
public final class Grading {
    /** A column left as it is: the footing itself, land between bank and cutting, water over the cutting, or too far. */
    public static final int NONE = Integer.MIN_VALUE;

    private Grading() {
    }

    /**
     * Each column's graded top, row by row as in {@code land}: the height its ground is banked up to (over its top) or
     * cut down to (under it), or {@link #NONE}. {@code footing} holds the floor of each column the building stands on,
     * and NONE everywhere else; the grading leans on the footing's edge.
     */
    public static int[] grade(Land land, int[] footing, int reach) {
        if (footing.length != land.top().length) {
            throw new IllegalArgumentException("footing of " + footing.length + " for " + land.top().length + " columns");
        }
        int[] edge = edge(land, footing);
        int[] grade = new int[footing.length];
        Arrays.fill(grade, NONE);
        int w = land.width();
        for (int i = 0; i < grade.length; i++) {
            if (footing[i] != NONE) {
                continue;
            }
            int x = i % w;
            int z = i / w;
            int bank = NONE;
            int cut = Integer.MAX_VALUE;
            for (int e : edge) {
                int dx = e % w - x;
                int dz = e / w - z;
                if (Math.abs(dx) > reach || Math.abs(dz) > reach) {
                    continue;
                }
                double out = Math.sqrt(dx * dx + dz * dz);
                if (out <= reach) {
                    int rings = (int) Math.ceil(out);
                    bank = Math.max(bank, footing[e] + 1 - rings);
                    cut = Math.min(cut, footing[e] + rings);
                }
            }
            int top = land.top()[i];
            if (bank != NONE && bank > top) {
                grade[i] = bank;
            } else if (cut != Integer.MAX_VALUE && cut < top && !land.wet()[i]) {
                grade[i] = cut;
            }
        }
        return grade;
    }

    /** The footing's edge: its columns with a side open to the land (only these can be nearest a column outside). */
    private static int[] edge(Land land, int[] footing) {
        int w = land.width();
        int d = land.depth();
        int[] edge = new int[footing.length];
        int n = 0;
        for (int i = 0; i < footing.length; i++) {
            if (footing[i] == NONE) {
                continue;
            }
            int x = i % w;
            int z = i / w;
            boolean open = x > 0 && footing[i - 1] == NONE || x < w - 1 && footing[i + 1] == NONE
                    || z > 0 && footing[i - w] == NONE || z < d - 1 && footing[i + w] == NONE;
            if (open) {
                edge[n++] = i;
            }
        }
        return Arrays.copyOf(edge, n);
    }
}
