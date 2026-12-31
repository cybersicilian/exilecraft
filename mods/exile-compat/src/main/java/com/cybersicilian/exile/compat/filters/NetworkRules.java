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
    public record Entry(FilterItemStack filter, long amount) {}

    private NetworkRules() {}

    public static boolean configured(AEKey key) {
        return key instanceof AEItemKey item && ItemRules.configured(item.getReadOnlyStack());
    }

    public static List<Entry> entries(KeyCounter keys) {
        List<Entry> rules = new ArrayList<>();
        for (var entry : keys) {
            if (entry.getLongValue() > 0 && configured(entry.getKey())) {
                var item = (AEItemKey) entry.getKey();
                rules.add(new Entry(ItemRules.compile(item.getReadOnlyStack()), entry.getLongValue()));
            }
        }
        return List.copyOf(rules);
    }

    public static long limit(List<Entry> rules, AEKey candidate) {
        if (rules.isEmpty() || !(candidate instanceof AEItemKey item)) return 0;
        Level level = ItemRules.context();
        long max = 0;
        for (Entry rule : rules) {
            if (rule.filter.test(level, item.getReadOnlyStack())) max = Math.max(max, rule.amount);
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
