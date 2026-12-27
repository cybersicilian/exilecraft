package com.cybersicilian.exile_commons.world;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * What should still be on the shelves. Workshop stock is never an opening balance.
 * Each real handover changes this minimum immediately, even before the first census.
 */
final class StoreCount {
    private final Map<String, Long> expected = new HashMap<>();

    // A missing legacy count is not a count of zero. Until the whole town has
    // been surveyed, remember which chunks contributed to the opening balance.
    private final Set<Long> covered = new HashSet<>();
    private boolean surveyed;

    boolean surveyed() { return surveyed; }
    boolean covered(long column) { return covered.contains(column); }

    /** First sightings are physical evidence. Never infer a shelf from the size of a workshop.
     * In a newly visible part of town, only previously unallocated book units can be old stock.
     * Re-observing a known area must never add its goods a second time. */
    void opening(Set<Long> fresh, boolean complete, Map<String, Long> found, ToDoubleFunction<String> books) {
        if (surveyed || !java.util.Collections.disjoint(fresh, covered)) return;
        if (covered.isEmpty()) {
            found.forEach(this::seen);
        } else {
            found.forEach((good, units) -> {
                long available = Math.max(0L, (long) Math.floor(books.applyAsDouble(good)));
                long unassigned = Math.max(0L, available - expected.getOrDefault(good, 0L));
                if (units > 0) moved(good, Math.min(unassigned, units));
            });
        }
        if (complete) surveyed = true;
        else covered.addAll(fresh);
        if (surveyed) covered.clear();
    }

    void moved(String good, long delta) {
        long before = expected.getOrDefault(good, 0L);
        if (delta <= -before) expected.remove(good);
        else expected.put(good, before + Math.min(delta, Long.MAX_VALUE - before));
    }

    /** A shop sees only loaded shelves. A sighting can raise the known minimum, never prove a loss. */
    boolean seen(String good, long units) {
        if (units <= expected.getOrDefault(good, 0L)) return false;
        expected.put(good, units);
        return true;
    }

    /** Workshop goods can still be sold while a shelf is cold. The rest must be available to withdraw. */
    int required(String good, double books, int units) {
        long workshop = Math.max(0L, (long) Math.floor(books) - expected.getOrDefault(good, 0L));
        return (int) Math.max(0L, units - workshop);
    }

    /** Only a complete count can retire the prior balance. Each shortage is returned once. */
    Map<String, Long> reconcile(Map<String, Long> held) {
        Map<String, Long> lost = new HashMap<>();
        expected.forEach((good, count) -> {
            long actual = held.getOrDefault(good, 0L);
            if (count > actual) lost.put(good, count - actual);
        });
        surveyed = true;
        covered.clear();
        expected.clear();
        held.forEach(this::seen);
        return lost;
    }

    void write(CompoundTag town) {
        town.remove("shelfCounts");
        town.remove("shelfCoverage");
        town.putBoolean("shelfSurveyed", surveyed);
        if (!surveyed && !covered.isEmpty()) town.putLongArray("shelfCoverage", covered.stream()
                .mapToLong(Long::longValue).sorted().toArray());
        if (expected.isEmpty()) return;
        CompoundTag counts = new CompoundTag();
        expected.forEach(counts::putLong);
        town.put("shelfCounts", counts);
    }

    void read(CompoundTag town) {
        expected.clear();
        covered.clear();
        surveyed = town.getBoolean("shelfSurveyed");
        if (!surveyed) for (long column : town.getLongArray("shelfCoverage")) covered.add(column);
        CompoundTag counts = town.getCompound("shelfCounts");
        for (String key : counts.getAllKeys()) {
            if (!key.isBlank() && counts.contains(key, Tag.TAG_LONG)) seen(key, counts.getLong(key));
        }
    }
}
