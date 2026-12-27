package com.cybersicilian.exile_commons.world;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * What should still be on the shelves. Workshop stock is never an opening balance.
 * Each real handover changes this minimum immediately, even before the first census.
 */
final class StoreCount {
    private final Map<String, Long> expected = new HashMap<>();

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
        expected.clear();
        held.forEach(this::seen);
        return lost;
    }

    void write(CompoundTag town) {
        if (expected.isEmpty()) return;
        CompoundTag counts = new CompoundTag();
        expected.forEach(counts::putLong);
        town.put("shelfCounts", counts);
    }

    void read(CompoundTag town) {
        expected.clear();
        CompoundTag counts = town.getCompound("shelfCounts");
        for (String key : counts.getAllKeys()) {
            if (!key.isBlank() && counts.contains(key, Tag.TAG_LONG)) seen(key, counts.getLong(key));
        }
    }
}
