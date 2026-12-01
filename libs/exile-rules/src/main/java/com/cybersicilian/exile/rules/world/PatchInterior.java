package com.cybersicilian.exile.rules.world;

import java.util.ArrayDeque;
import java.util.Optional;

/**
 * The deepest point of a patch on a grid: of the cells connected to a start cell (four ways) that are in the patch,
 * the one farthest from any cell outside it, counting the grid's edge as outside. Distance is in cells, measured
 * eight ways (a diagonal step counts one), so a square patch's centre is its deepest point. Ties go to the cell
 * nearest the patch's centroid, then to the lowest index, so the answer doesn't depend on where the search started.
 *
 * <p>Used to put a landmark at the heart of a biome patch from a coarse sample of the biome map (the ziggurat at the
 * centre of the Scintillant Sands), but it knows nothing of biomes.
 */
public final class PatchInterior {
    /** A cell and its depth: 1 for a cell on the patch's rim, more toward its heart. */
    public record Cell(int x, int z, int depth) {
    }

    private PatchInterior() {
    }

    /**
     * The deepest cell of the patch holding (startX, startZ) in {@code in[x][z]} (true = in the patch), or empty when
     * the start is outside the grid or the patch.
     */
    public static Optional<Cell> find(boolean[][] in, int startX, int startZ) {
        int w = in.length;
        if (w == 0) return Optional.empty();
        int h = in[0].length;
        if (startX < 0 || startZ < 0 || startX >= w || startZ >= h || !in[startX][startZ]) return Optional.empty();
        boolean[] patch = new boolean[w * h];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        patch[startX * h + startZ] = true;
        queue.add(startX * h + startZ);
        long sumX = 0, sumZ = 0;
        int count = 0;
        int[][] four = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!queue.isEmpty()) {
            int i = queue.poll();
            int x = i / h, z = i % h;
            sumX += x;
            sumZ += z;
            count++;
            for (int[] d : four) {
                int nx = x + d[0], nz = z + d[1];
                if (nx >= 0 && nz >= 0 && nx < w && nz < h && in[nx][nz] && !patch[nx * h + nz]) {
                    patch[nx * h + nz] = true;
                    queue.add(nx * h + nz);
                }
            }
        }
        int[] depth = depths(patch, w, h);
        double cx = (double) sumX / count, cz = (double) sumZ / count;
        int best = -1;
        double bestD = 0;
        for (int i = 0; i < w * h; i++) {
            if (!patch[i]) continue;
            double d = Math.hypot(i / h - cx, i % h - cz);
            if (best < 0 || depth[i] > depth[best] || (depth[i] == depth[best] && d < bestD)) {
                best = i;
                bestD = d;
            }
        }
        return Optional.of(new Cell(best / h, best % h, depth[best]));
    }

    /** Each patch cell's distance, eight ways, to the nearest cell outside the patch or off the grid. */
    static int[] depths(boolean[] patch, int w, int h) {
        int[] depth = new int[w * h];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int i = 0; i < w * h; i++) {
            int x = i / h, z = i % h;
            if (patch[i] && (x == 0 || z == 0 || x == w - 1 || z == h - 1 || touchesOutside(patch, w, h, x, z))) {
                depth[i] = 1;
                queue.add(i);
            }
        }
        while (!queue.isEmpty()) {
            int i = queue.poll();
            int x = i / h, z = i % h;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int nx = x + dx, nz = z + dz;
                    if (nx < 0 || nz < 0 || nx >= w || nz >= h) continue;
                    int n = nx * h + nz;
                    if (patch[n] && depth[n] == 0) {
                        depth[n] = depth[i] + 1;
                        queue.add(n);
                    }
                }
            }
        }
        return depth;
    }

    private static boolean touchesOutside(boolean[] patch, int w, int h, int x, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int nx = x + dx, nz = z + dz;
                if (nx >= 0 && nz >= 0 && nx < w && nz < h && !patch[nx * h + nz]) return true;
            }
        }
        return false;
    }
}
