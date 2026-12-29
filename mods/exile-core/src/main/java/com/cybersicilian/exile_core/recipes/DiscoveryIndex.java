package com.cybersicilian.exile_core.recipes;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/** Compact chains of source indices waiting on one discovery each. Release variants in source
 * order even when several families arrive together. Replacing a character drops the entire index. */
final class DiscoveryIndex {
    private final Object2IntOpenHashMap<String> heads = new Object2IntOpenHashMap<>();
    // Keep JEI's original registry keys. No new string for every hidden item in a large pack.
    private final Object2IntOpenHashMap<ResourceLocation> items = new Object2IntOpenHashMap<>();
    private int[] links = new int[0];
    private final BitSet ready = new BitSet();

    void defer(String family, int index) { link(index, heads.put(family, index + 1)); }

    void deferItem(ResourceLocation item, int index) { link(index, items.put(item, index + 1)); }

    private void link(int index, int next) {
        if (index >= links.length) links = Arrays.copyOf(links, Math.max(index + 1, Math.max(64, links.length * 2)));
        links[index] = next;
    }

    void release(List<String> ids) {
        for (String id : ids) {
            release(heads.removeInt(id));
            if (!items.isEmpty()) {
                var key = ResourceLocation.tryParse(id);
                if (key != null) release(items.removeInt(key));
            }
        }
    }

    private void release(int head) {
        for (int i = head; i != 0; i = links[i - 1]) ready.set(i - 1);
    }

    boolean pending() { return !ready.isEmpty(); }

    int poll() {
        int index = ready.nextSetBit(0);
        if (index >= 0) ready.clear(index);
        return index;
    }
}
