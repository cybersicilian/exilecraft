package com.cybersicilian.exile.compat.filters;

import appeng.api.networking.storage.IStorageService;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.level.Level;

/** Compile once per partition. A rule never rewrites an AE key or its stored amount. */
public final class NetworkRules {
    public record Entry(AEItemKey sample, FilterItemStack filter, long amount) {}

    private NetworkRules() {}

    public static boolean configured(AEKey key) {
        return key instanceof AEItemKey item && ItemRules.configured(item.getReadOnlyStack());
    }

    /** Match positive stored items only. A rule is never counted as its own stock. */
    public static boolean matches(AEKey sample, AEKey candidate) {
        return candidate instanceof AEItemKey item && !candidate.equals(sample) && sample instanceof AEItemKey rule
                && ItemRules.matches(rule.getReadOnlyStack(), item.getReadOnlyStack());
    }

    public static long total(KeyCounter stock, AEKey sample) {
        if (!(sample instanceof AEItemKey item)) return 0;
        FilterItemStack filter = ItemRules.compile(item.getReadOnlyStack());
        Level level = ItemRules.context();
        long total = 0;
        for (var entry : stock) {
            long amount = entry.getLongValue();
            if (amount <= 0 || !(entry.getKey() instanceof AEItemKey candidate) || sample.equals(candidate)) continue;
            if (filter.test(level, candidate.getReadOnlyStack())) {
                if (Long.MAX_VALUE - total < amount) return Long.MAX_VALUE;
                total += amount;
            }
        }
        return total;
    }

    /** Keep AE's exact/fuzzy readout and ExtendedAE's upper/lower thresholds on a private one-key view. */
    public static KeyCounter reading(KeyCounter stock, AEKey sample) {
        if (!configured(sample)) return stock;
        var reading = new KeyCounter();
        long matched = total(stock, sample);
        if (matched > 0) reading.add(sample, matched);
        return reading;
    }

    public static List<Entry> entries(KeyCounter keys) {
        List<Entry> rules = new ArrayList<>();
        for (var entry : keys) {
            if (entry.getLongValue() > 0 && configured(entry.getKey())) {
                var item = (AEItemKey) entry.getKey();
                rules.add(new Entry(item, ItemRules.compile(item.getReadOnlyStack()), entry.getLongValue()));
            }
        }
        return List.copyOf(rules);
    }

    public static long limit(List<Entry> rules, AEKey candidate) {
        if (rules.isEmpty() || !(candidate instanceof AEItemKey item)) return 0;
        Level level = ItemRules.context();
        long max = 0;
        for (Entry rule : rules) {
            if (!rule.sample.equals(item) && rule.filter.test(level, item.getReadOnlyStack())) max = Math.max(max, rule.amount);
        }
        return max;
    }

    /** Resolve a rule against live positive stock only. Leave extraction, energy and scheduling to the bus. */
    public static AEKey stock(IStorageService storage, AEKey sample, Predicate<AEKey> eligible) {
        if (!configured(sample)) return sample;
        FilterItemStack filter = ItemRules.compile(((AEItemKey) sample).getReadOnlyStack());
        Level level = ItemRules.context();
        for (var entry : storage.getCachedInventory()) {
            if (entry.getLongValue() > 0 && entry.getKey() instanceof AEItemKey item
                    && !sample.equals(item) && filter.test(level, item.getReadOnlyStack()) && eligible.test(item)) return item;
        }
        return null;
    }
}
