package com.cybersicilian.exile_core.progress.client;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Whether far terrain stands beyond the loaded chunks, by compass sector. Fifteen rays, fixed to the world and 24
 * degrees apart, are sampled in bands outward from the render distance. A sector whose first band is confirmed
 * missing is {@link #CLOSED}: nothing stands behind a chunk that loads there, so the fog has to end inside the loaded
 * edge. A column missing farther out draws the fog in to just short of it. Unavailable data (a disconnected level) is
 * unknown and never closes a sector; a sector not yet read keeps what it had, so turning or walking never opens a
 * view that was closed.
 */
final class HorizonCover {
    interface Probe {
        /** True or false for a column that is or isn't there; null when that can't be known. */
        Boolean present(int x, int z);
    }

    static final int SECTORS = 15, STEP = 360 / SECTORS;
    /** A sector with nothing behind the loaded edge. */
    static final int CLOSED = 0;
    private static final int READS = 24, BAND = 64, REACH = 512, SHORT = 48, FACING = 3;

    private record Sample(boolean present, long until) {}
    private final Map<Long,Sample> samples = new HashMap<>();

    /** The sector a yaw (Minecraft's: 0 is south, 90 west) looks along. */
    static int sector(double yaw) {
        return Math.floorMod(Math.round((float) (yaw / STEP)), SECTORS);
    }

    /** Every sector closed: what is assumed before the first answer. */
    static int[] closed() {
        return new int[SECTORS];
    }

    /** The nearest edge among the sectors within {@code spread} degrees of {@code yaw}. */
    static int facing(int[] edges, double yaw, int spread) {
        int at = sector(yaw), reach = spread / STEP, edge = Integer.MAX_VALUE;
        for (int i = -reach; i <= reach; i++) edge = Math.min(edge, edges[Math.floorMod(at + i, SECTORS)]);
        return edge;
    }

    /**
     * Called by one worker. Each sector's edge in blocks: {@link #CLOSED}, the distance just short of a missing
     * column, or {@code lod} where nothing is known to be missing. The first band is read all round, nearest the
     * view first; the bands beyond only where the camera faces, so a stream of misses cannot starve the near ring.
     */
    int[] sweep(int x, int z, double yaw, int view, int lod, long now, int[] previous, Probe probe) {
        samples.values().removeIf(s -> now >= s.until);
        if (samples.size() > 1024) samples.clear();
        int[] edges = new int[SECTORS];
        Arrays.fill(edges, lod);
        boolean[] known = new boolean[SECTORS];
        int reads = 0, at = sector(yaw), first = view + 32;
        for (int d = first; d < Math.min(lod, view + REACH); d += BAND) {
            int rays = d == first ? SECTORS / 2 : FACING;
            for (int i = 0; i <= 2 * rays; i++) {
                // 0, +1, -1, +2, -2 ... outward from where the camera looks.
                int ray = Math.floorMod(at + ((i & 1) == 1 ? (i + 1) / 2 : -i / 2), SECTORS);
                if (d - SHORT >= edges[ray]) continue;
                double angle = Math.toRadians(ray * STEP);
                int bx = x - (int) Math.round(Math.sin(angle) * d);
                int bz = z + (int) Math.round(Math.cos(angle) * d);
                // Cache the actual chunk, not the entire DH section. Sections may
                // be partially populated just outside the vanilla view.
                long key = ((long) (bx >> 4) << 32) | ((bz >> 4) & 0xffffffffL);
                Sample sample = samples.get(key);
                if (sample == null && reads < READS) {
                    reads++;
                    Boolean present = probe.present(bx, bz);
                    if (present == null) {
                        if (d == first) known[ray] = true;
                        continue;
                    }
                    sample = new Sample(present, now + (present ? 120_000 : 3_000));
                    samples.put(key, sample);
                }
                if (sample == null) continue;
                if (d == first) known[ray] = true;
                if (!sample.present) edges[ray] = d == first ? CLOSED : d - SHORT;
            }
        }
        for (int ray = 0; ray < SECTORS; ray++) {
            if (!known[ray] && previous != null) edges[ray] = Math.min(edges[ray], previous[ray]);
        }
        return edges;
    }
}
