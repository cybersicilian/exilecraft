package com.cybersicilian.exile.rules.command;

import java.util.ArrayList;
import java.util.List;

/**
 * A wall planned from a command post (docs/plans/command-post-rts.md, the plan table): the columns a line dragged on
 * the ground covers, and how high the wall stands. Each column shares an edge with the one before, so a diagonal wall
 * leaves no corner gap for a mob to squeeze through or for the edge survey's ray to slip past
 * (docs/invasions-and-defense.md, the weak points). No Minecraft types.
 */
public final class WallPlan {
    /** The longest wall one drag plans; a longer drag stops here. */
    public static final int MAX_COLUMNS = 48;
    /** Heights a wall can be planned at; 3 is the default, a wall walkers can't step or jump. */
    public static final int MIN_HEIGHT = 1, MAX_HEIGHT = 6, DEFAULT_HEIGHT = 3;

    private WallPlan() {
    }

    /** One column of the wall, by block x and z. */
    public record Column(int x, int z) {
    }

    /** {@code h} kept within {@link #MIN_HEIGHT} and {@link #MAX_HEIGHT}. */
    public static int height(int h) {
        return Math.max(MIN_HEIGHT, Math.min(MAX_HEIGHT, h));
    }

    /** The next height in the plan table's cycle: one more, and back to {@link #MIN_HEIGHT} after the tallest. */
    public static int nextHeight(int h) {
        return h >= MAX_HEIGHT ? MIN_HEIGHT : height(h) + 1;
    }

    /**
     * The columns from ({@code x0}, {@code z0}) to ({@code x1}, {@code z1}), both ends included, each a step along x
     * or along z from the one before (never both), keeping as close to the straight line as the grid allows. A line
     * longer than {@link #MAX_COLUMNS} columns stops there.
     */
    public static List<Column> line(int x0, int z0, int x1, int z1) {
        int dx = Math.abs(x1 - x0), dz = Math.abs(z1 - z0);
        int sx = Integer.signum(x1 - x0), sz = Integer.signum(z1 - z0);
        List<Column> out = new ArrayList<>(Math.min(MAX_COLUMNS, dx + dz + 1));
        int x = x0, z = z0, ix = 0, iz = 0;
        out.add(new Column(x, z));
        while ((ix < dx || iz < dz) && out.size() < MAX_COLUMNS) {
            // Step along x while the x side of the next cell boundary comes first: (0.5 + ix) / dx < (0.5 + iz) / dz.
            if ((long) (1 + 2 * ix) * dz < (long) (1 + 2 * iz) * dx) {
                x += sx;
                ix++;
            } else {
                z += sz;
                iz++;
            }
            out.add(new Column(x, z));
        }
        return List.copyOf(out);
    }
}
