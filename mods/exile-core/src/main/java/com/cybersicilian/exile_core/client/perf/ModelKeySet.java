package com.cybersicilian.exile_core.client.perf;

import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import java.util.Arrays;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;

/**
 * ModernFix emits a block's variants together. Index its first run by variant
 * with 16-bit offsets into the original ordered pages. Later inventory keys,
 * large tails and unrelated entries stay in the general index.
 */
public final class ModelKeySet<E> extends AppendOnlySet<E> {
    private static final int MAX_BITS = 12;
    private static final int MAX_IDS = 131072;
    private final int maxIds;
    private final Object2ObjectOpenHashMap<ResourceLocation, Run> runs;
    private final char[][] scratch = new char[MAX_BITS + 1][];
    private final char[][] recent = new char[MAX_BITS + 1][];
    private ResourceLocation last;
    private Run active, previous;
    private boolean borrowed;

    public ModelKeySet(int expected) {
        super(Math.min(expected / 32, 65536));
        // Reserve group records for variant-heavy sets. Keep short or scattered
        // sets from paying an object plus a table slot for every distinct ID.
        maxIds = Math.clamp(expected / 16, 1024, MAX_IDS);
        runs = new Object2ObjectOpenHashMap<>(Math.min(expected / 16, 98304));
    }

    private static final class Run {
        final int start;
        int count = 1;
        char[] offsets;
        Run(int start) { this.start = start; }
    }

    // Only runs of actual model keys enter this index. Offset zero represents
    // the first key, tested separately so it also marks an empty hash bucket.
    private String variant(int index) {
        return ((ModelResourceLocation) at(index)).variant();
    }

    private int find(Run run, String variant) {
        char[] offsets = run.offsets;
        int mask = offsets.length - 1;
        int pos = HashCommon.mix(variant.hashCode()) & mask;
        // A borrowed table may describe a longer grid. Linear probing in insertion
        // order makes later offsets equivalent to empty slots for any prefix.
        while (offsets[pos] != 0 && offsets[pos] < run.count) {
            if (variant(run.start + offsets[pos]).equals(variant)) break;
            pos = (pos + 1) & mask;
        }
        return pos;
    }

    private void grow(Run run) {
        // If the previous grid was large, skip several tiny rehashes. Bound
        // the cost of guessing wrong at a switch to short grids.
        int bits = run.offsets == null && previous != null && previous.count >= 48 ? 6 : 2;
        while (run.count * 4 > (1 << bits) * 3) bits++;
        if (run.offsets != null && !borrowed)
            scratch[Integer.numberOfTrailingZeros(run.offsets.length)] = run.offsets;
        borrowed = false;
        char[] table = scratch[bits];
        if (table == null) table = new char[1 << bits];
        else {
            scratch[bits] = null;
            Arrays.fill(table, (char) 0);
        }
        run.offsets = table;
        for (int i = 1; i < run.count; i++)
            table[find(run, variant(run.start + i))] = (char) i;
    }

    // Finished runs never change. Equal probe layouts can share an array
    // even when their strings differ, because every hit checks its own keys.
    private void finishRun() {
        if (!borrowed && active != null && active.offsets != null) {
            int bits = Integer.numberOfTrailingZeros(active.offsets.length);
            if (Arrays.equals(active.offsets, recent[bits])) {
                scratch[bits] = active.offsets;
                active.offsets = recent[bits];
            } else recent[bits] = active.offsets;
        }
        previous = active;
        borrowed = false;
        last = null;
        active = null;
    }

    private boolean present(Run run, String value) {
        if (variant(run.start).equals(value)) return true;
        if (run.offsets == null) return false;
        int offset = run.offsets[find(run, value)];
        return offset != 0 && offset < run.count;
    }

    @Override public boolean contains(Object key) {
        if (key instanceof ModelResourceLocation model && model.id() != null) {
            Run run = runs.get(model.id());
            if (run != null && present(run, model.variant())) return true;
        }
        return super.contains(key);
    }

    @Override public boolean add(E key) {
        if (key instanceof ModelResourceLocation model && model.id() != null) {
            ResourceLocation id = model.id();
            Run run = id == last ? active : runs.get(id);
            if (run == null && runs.size() < maxIds) {
                finishRun();
                last = id;
                active = new Run(size());
                runs.put(id, active);
                append(key);
                return true;
            }
            if (run != null) {
                String value = model.variant();
                // Equal prefixes are necessarily duplicate-free. Never write to
                // a borrowed table, even if the next grid only differs at the end.
                if (run == active && previous != null && (run.count == 1 || borrowed)
                        && run.count < previous.count
                        && variant(previous.start + run.count).equals(value)
                        && (borrowed || variant(previous.start).equals(variant(run.start)))) {
                    borrowed = true;
                    run.offsets = previous.offsets;
                    run.count++;
                    append(key);
                    return true;
                }
                if (variant(run.start).equals(value)) return false;
                int pos = run.offsets == null ? -1 : find(run, value);
                if (pos >= 0 && run.offsets[pos] != 0 && run.offsets[pos] < run.count) return false;
                if (run == active && run.count <= (1 << MAX_BITS) * 3 / 4) {
                    if (borrowed || run.offsets == null || run.count * 4 > run.offsets.length * 3) {
                        grow(run);
                        pos = find(run, value);
                    }
                    run.offsets[pos] = (char) run.count++;
                    append(key);
                    return true;
                }
            }
        }
        if (!super.add(key)) return false;
        finishRun();
        return true;
    }
}
