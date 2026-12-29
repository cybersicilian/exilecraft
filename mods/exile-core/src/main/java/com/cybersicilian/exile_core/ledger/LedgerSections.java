package com.cybersicilian.exile_core.ledger;

import net.minecraft.nbt.CompoundTag;

/** A per-connection baseline. A missing key in a delta means unchanged, never deleted.
 * A removal or revision mismatch requires a full replacement. Nested tags are replaced whole. */
public final class LedgerSections {
    private int revision;
    private CompoundTag snapshot = new CompoundTag();

    public int revision() { return revision; }

    public boolean canPatch(int base, CompoundTag next) {
        return base != 0 && base == revision && next.getAllKeys().containsAll(snapshot.getAllKeys());
    }

    public CompoundTag changes(CompoundTag next) {
        var changed = new CompoundTag();
        for (String key : next.getAllKeys()) {
            var value = next.get(key);
            if (!value.equals(snapshot.get(key))) changed.put(key, value);
        }
        return changed;
    }

    /** Null asks the receiver to request a full replacement before displaying any of the patch. */
    public CompoundTag apply(int base, int next, CompoundTag data) {
        if (base != 0 && base != revision) return null;
        if (base == 0) snapshot = new CompoundTag();
        for (String key : data.getAllKeys()) snapshot.put(key, data.get(key).copy());
        revision = next;
        return snapshot;
    }
}
