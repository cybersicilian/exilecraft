package com.cybersicilian.exile_commons.keeping;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The chunk tickets one level holds, per claim id, so a day's upkeep forces and releases only the difference
 * between what a claim holds and what it should hold (#2864). Cells are packed as vanilla's {@code ChunkPos.asLong}:
 * x in the low 32 bits, z in the high. Pure bookkeeping: the caller does the forcing.
 */
public final class TicketLedger {
    private final Map<UUID, Set<Long>> held = new HashMap<>();

    /** The cells to force and to release to bring one owner to its wanted set. */
    public record Change(long[] force, long[] release) {
        public boolean none() {
            return force.length == 0 && release.length == 0;
        }
    }

    public static long pack(int x, int z) {
        return (x & 0xFFFFFFFFL) | ((z & 0xFFFFFFFFL) << 32);
    }

    public static int x(long cell) {
        return (int) cell;
    }

    public static int z(long cell) {
        return (int) (cell >>> 32);
    }

    /** Notes a ticket that already exists (one kept from the save on load). */
    public void record(UUID owner, long cell) {
        held.computeIfAbsent(owner, o -> new HashSet<>()).add(cell);
    }

    /** Owners that hold at least one ticket. */
    public Set<UUID> owners() {
        return Collections.unmodifiableSet(held.keySet());
    }

    public Set<Long> heldBy(UUID owner) {
        return Collections.unmodifiableSet(held.getOrDefault(owner, Set.of()));
    }

    /** Sets the owner's tickets to exactly {@code wanted} and returns what had to change; an unchanged claim changes nothing. */
    public Change reconcile(UUID owner, long[] wanted) {
        Set<Long> have = held.getOrDefault(owner, Set.of());
        Set<Long> want = new HashSet<>(wanted.length * 2);
        List<Long> force = new ArrayList<>();
        for (long cell : wanted) {
            if (want.add(cell) && !have.contains(cell)) {
                force.add(cell);
            }
        }
        List<Long> release = new ArrayList<>();
        for (long cell : have) {
            if (!want.contains(cell)) {
                release.add(cell);
            }
        }
        if (want.isEmpty()) {
            held.remove(owner);
        } else if (!force.isEmpty() || !release.isEmpty()) {
            held.put(owner, want);
        }
        return new Change(unbox(force), unbox(release));
    }

    private static long[] unbox(List<Long> cells) {
        long[] out = new long[cells.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = cells.get(i);
        }
        return out;
    }
}
