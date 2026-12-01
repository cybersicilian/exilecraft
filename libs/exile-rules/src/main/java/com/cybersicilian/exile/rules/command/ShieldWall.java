package com.cybersicilian.exile.rules.command;

import java.util.ArrayList;
import java.util.List;

/**
 * Where a shield wall stands (Exile Command, #1048; docs/invasions-and-command.md § "From Villager Recruits"): the
 * shield bearers in one line through the clicked spot, shoulder to shoulder and square to the way it faces, and the
 * rest of the selection in ranks behind it, one block apart, each rank as wide as the wall and centred on it.
 */
public final class ShieldWall {
    /** How far ahead of a bearer's slot the point it faces is set. */
    public static final int FACE_AHEAD = 4;

    private ShieldWall() {
    }

    /**
     * Slot offsets {dx, dz} from the spot for a wall facing {@code (fx, fz)}, a horizontal unit step such as (0, 1)
     * for south: first the {@code shields} front-line slots, west to east (or north to south) along the line, then
     * the {@code others}' slots rank by rank behind it.
     */
    public static List<int[]> layout(int shields, int others, int fx, int fz) {
        if (Math.abs(fx) + Math.abs(fz) != 1) throw new IllegalArgumentException("facing must be one horizontal step");
        if (shields < 0 || others < 0) throw new IllegalArgumentException("negative count");
        int lx = -fz, lz = fx; // along the line
        List<int[]> out = new ArrayList<>(shields + others);
        rank(out, shields, 0, lx, lz, fx, fz);
        int width = Math.max(shields, 1);
        for (int done = 0, r = 1; done < others; r++) {
            int m = Math.min(width, others - done);
            rank(out, m, r, lx, lz, fx, fz);
            done += m;
        }
        return out;
    }

    private static void rank(List<int[]> out, int m, int back, int lx, int lz, int fx, int fz) {
        for (int i = 0; i < m; i++) {
            int k = i - (m - 1) / 2;
            out.add(new int[] {k * lx - back * fx, k * lz - back * fz});
        }
    }
}
