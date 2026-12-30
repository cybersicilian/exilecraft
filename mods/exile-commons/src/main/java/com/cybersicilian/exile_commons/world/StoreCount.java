package com.cybersicilian.exile_commons.world;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * What should still be on the shelves. Workshop stock is never an opening balance.
 * Each real handover changes this minimum immediately, even before the first census.
 */
final class StoreCount {
    private final Map<String, Long> expected = new HashMap<>();
    // Paid for on the books by a dawn while these shelves were out of view.
    private final Map<String, Long> used = new HashMap<>();

    // A missing legacy count is not a count of zero. Until the whole town has
    // been surveyed, remember which chunks contributed to the opening balance.
    private final Set<Long> covered = new HashSet<>();
    // Only part of the opening book balance can still be in unseen columns.
    // A later sale, freight receipt or workshop mutation must not resize it.
    private final Map<String, Long> unseen = new HashMap<>();
    // Fresh stock might be a previous sighting, moved between rooms.
    // Keep that uncertainty separate until the first complete count.
    private final Map<String, Long> overlap = new HashMap<>();
    private final Map<String, Long> receipts = new HashMap<>();
    private boolean openingKnown;
    private boolean surveyed;

    boolean surveyed() { return surveyed; }
    boolean covered(long column) { return covered.contains(column); }

    /** Never post an expected loss from a book entry alone. A new column must
     * supply physical evidence, capped at the unallocated initial book stock. */
    void opening(Set<Long> fresh, boolean complete, Map<String, Long> found, Map<String, Double> books) {
        if (surveyed || !java.util.Collections.disjoint(fresh, covered) || fresh.isEmpty() && !complete) return;
        boolean first = covered.isEmpty();
        if (first) found.forEach(this::seen);
        // Older partially covered saves lack this snapshot. Start once from
        // the remaining balance before counting any newly surveyed rooms.
        if (!openingKnown && (!complete || !first)) {
            books.forEach((good, stock) -> {
                long whole = Math.max(0L, (long) Math.floor(stock));
                long spare = whole - expected.getOrDefault(good, 0L);
                if (spare > 0) unseen.put(good, spare);
            });
            openingKnown = true;
        }
        if (!first) found.forEach((good, units) -> {
            long spare = unseen.getOrDefault(good, 0L);
            long before = expected.getOrDefault(good, 0L);
            long add = Math.min(Long.MAX_VALUE - before, Math.min(spare, units));
            if (add > 0) {
                expected.put(good, before + add);
                overlap.merge(good, add, Long::sum);
            }
            seen(good, units);
            if (add <= 0) return;
            if (add == spare) unseen.remove(good);
            else unseen.put(good, spare - add);
        });
        if (complete) finishOpening();
        else covered.addAll(fresh);
    }

    private void finishOpening() {
        surveyed = true;
        covered.clear();
        unseen.clear();
        openingKnown = false;
    }

    private static void set(Map<String, Long> counts, String good, long units) {
        if (units <= 0) counts.remove(good);
        else counts.put(good, units);
    }

    void moved(String good, long delta) {
        long before = expected.getOrDefault(good, 0L);
        long after = delta <= -before ? 0L : before + Math.min(delta, Long.MAX_VALUE - before);
        set(expected, good, after);
        if (delta > 0 && openingKnown) {
            long recorded = receipts.getOrDefault(good, 0L);
            set(receipts, good, recorded + Math.min(after - before, Long.MAX_VALUE - recorded));
        } else if (after < before) {
            set(overlap, good, Math.min(after, overlap.getOrDefault(good, 0L)));
            set(receipts, good, Math.min(after, receipts.getOrDefault(good, 0L)));
        }
    }

    /** A simultaneous sighting proves distinct units even across several rooms. */
    boolean seen(String good, long units) {
        long before = expected.getOrDefault(good, 0L);
        long possible = overlap.getOrDefault(good, 0L);
        if (units <= before - possible) return false;
        set(overlap, good, before - units);
        if (units > before) expected.put(good, units);
        return true;
    }

    /**
     * Only a previously counted piece can fund a workshop. A book surplus is spent first.
     * Never infer consumption from an opening balance or a partial view of a legacy town.
     */
    Map<String, Long> beforeWork(Map<String, Double> books, java.util.function.Predicate<String> material) {
        if (!surveyed || expected.isEmpty()) return Map.of();
        var backed = new HashMap<String, Long>();
        expected.forEach((good, count) -> {
            if (!material.test(good)) return;
            long units = Math.min(available(good, count), (long) Math.floor(books.getOrDefault(good, 0.0)));
            if (units > 0) backed.put(good, units);
        });
        return backed;
    }

    void afterWork(Map<String, Long> before, Map<String, Double> books) {
        before.forEach((good, count) -> {
            long spent = count - (long) Math.floor(books.getOrDefault(good, 0.0));
            if (spent > 0) used.merge(good, spent, Long::sum);
        });
    }

    long available(String good, long count) {
        return Math.max(0L, count - used.getOrDefault(good, 0L));
    }

    /** Called after a complete survey. Only the units actually withdrawn clear a receipt. */
    int collect(int budget, java.util.function.ToIntBiFunction<String, Integer> withdraw) {
        int total = 0;
        for (String good : new java.util.TreeSet<>(used.keySet())) {
            int ask = (int) Math.min(used.get(good), budget - total);
            if (ask <= 0) break;
            int taken = withdraw.applyAsInt(good, ask);
            if (taken < 0 || taken > ask) throw new IllegalArgumentException("withdrawn " + taken + " of " + ask);
            set(used, good, used.get(good) - taken);
            total += taken;
        }
        return total;
    }

    /** Workshop goods can still be sold while a shelf is cold. The rest must be available to withdraw. */
    int required(String good, double books, int units) {
        long workshop = Math.max(0L, (long) Math.floor(books) - available(good, expected.getOrDefault(good, 0L)));
        return (int) Math.max(0L, units - workshop);
    }

    /** Only a complete count can retire the prior balance. Each shortage is returned once. */
    Map<String, Long> reconcile(Map<String, Long> held) {
        Map<String, Long> lost = new HashMap<>();
        expected.forEach((good, count) -> {
            long actual = held.getOrDefault(good, 0L);
            if (count <= actual) return;
            // No transfer means a sack seen in two rooms may be the same sack.
            // Never erase a confirmed loss. Any further inferred loss must
            // fit both the frozen opening balance and actual freight received.
            long certain = count - overlap.getOrDefault(good, 0L) - actual;
            long limit = Math.max(certain, receipts.getOrDefault(good, 0L));
            if (limit <= 0) return;
            long missing = Math.min(count - actual, limit);
            long owing = used.getOrDefault(good, 0L);
            // Do not debit a piece twice if it already left with a worker.
            set(used, good, owing - missing);
            if (missing > owing) lost.put(good, missing - owing);
        });
        finishOpening();
        overlap.clear();
        receipts.clear();
        expected.clear();
        held.forEach(this::seen);
        return lost;
    }

    private static void save(CompoundTag town, String key, Map<String, Long> values, boolean keepEmpty) {
        town.remove(key);
        if (values.isEmpty() && !keepEmpty) return;
        CompoundTag counts = new CompoundTag();
        values.forEach(counts::putLong);
        town.put(key, counts);
    }

    private static void load(CompoundTag town, String key, Map<String, Long> values) {
        values.clear();
        CompoundTag counts = town.getCompound(key);
        for (String id : counts.getAllKeys()) {
            if (!id.isBlank() && counts.contains(id, Tag.TAG_LONG) && counts.getLong(id) > 0)
                values.put(id, counts.getLong(id));
        }
    }

    void write(CompoundTag town) {
        town.remove("shelfCoverage");
        town.putBoolean("shelfSurveyed", surveyed);
        if (!surveyed && !covered.isEmpty()) town.putLongArray("shelfCoverage", covered.stream()
                .mapToLong(Long::longValue).sorted().toArray());
        save(town, "shelfCounts", expected, false);
        save(town, "shelfUsed", used, false);
        // An empty frozen allowance is different from an older save with no snapshot.
        save(town, "shelfOpening", unseen, openingKnown);
        save(town, "shelfOverlap", overlap, false);
        save(town, "shelfReceipts", receipts, false);
    }

    void read(CompoundTag town) {
        covered.clear();
        surveyed = town.getBoolean("shelfSurveyed");
        if (!surveyed) for (long column : town.getLongArray("shelfCoverage")) covered.add(column);
        openingKnown = !surveyed && !covered.isEmpty() && town.contains("shelfOpening", Tag.TAG_COMPOUND);
        load(town, "shelfCounts", expected);
        load(town, "shelfUsed", used);
        used.replaceAll((good, n) -> Math.min(n, expected.getOrDefault(good, 0L)));
        used.values().removeIf(n -> n <= 0);
        load(town, "shelfOpening", unseen);
        if (!openingKnown) unseen.clear();
        load(town, "shelfOverlap", overlap);
        overlap.replaceAll((good, possible) -> Math.min(possible, expected.getOrDefault(good, 0L)));
        load(town, "shelfReceipts", receipts);
    }
}
