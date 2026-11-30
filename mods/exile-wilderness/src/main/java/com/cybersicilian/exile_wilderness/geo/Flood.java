package com.cybersicilian.exile_wilderness.geo;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * A bounded flood fill over a grid of samples (8-neighbour, so a thin diagonal river stays one piece): the connected
 * run of grid points that pass a test, from a start point, up to a cap. Pure; the test is whatever the caller reads.
 */
public final class Flood {
    /** The run: sorted packed grid keys, the smallest key (the run's id), and whether it closed under the cap. */
    public record Run(long[] keys, long id, boolean closed) {
        public int size() {
            return keys.length;
        }
    }

    /** A test on grid coordinates (gx, gz), not blocks. */
    public interface GridTest {
        boolean test(int gx, int gz);
    }

    private Flood() {
    }

    public static Run fill(int gx, int gz, GridTest test, int cap) {
        if (!test.test(gx, gz)) {
            return new Run(new long[0], Seeded.pack(gx, gz), true);
        }
        Set<Long> seen = new HashSet<>();
        Set<Long> rejected = new HashSet<>();
        ArrayDeque<Long> queue = new ArrayDeque<>();
        long start = Seeded.pack(gx, gz);
        seen.add(start);
        queue.add(start);
        boolean closed = true;
        while (!queue.isEmpty()) {
            long k = queue.poll();
            int x = Seeded.unpackX(k);
            int z = Seeded.unpackZ(k);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    long n = Seeded.pack(x + dx, z + dz);
                    if (seen.contains(n) || rejected.contains(n)) {
                        continue;
                    }
                    if (!test.test(x + dx, z + dz)) {
                        rejected.add(n);
                    } else if (seen.size() >= cap) {
                        closed = false; // more of the run lies past the cap
                    } else {
                        seen.add(n);
                        queue.add(n);
                    }
                }
            }
        }
        long[] keys = seen.stream().mapToLong(Long::longValue).toArray();
        Arrays.sort(keys);
        return new Run(keys, keys[0], closed);
    }
}
