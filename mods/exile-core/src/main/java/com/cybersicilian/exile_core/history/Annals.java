package com.cybersicilian.exile_core.history;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/** What one character knows of history: the Chronicle entries they have learned, and those they have only glimpsed. */
public final class Annals implements INBTSerializable<CompoundTag> {
    /** Past this many, ids the Chronicle has let go of (it keeps only so many minor lines) are dropped. */
    static final int PRUNE_AT = 4096;

    private final LongSet known = new LongOpenHashSet(), glimpsed = new LongOpenHashSet();

    long heardOn = Long.MIN_VALUE;
    long studiedOn = Long.MIN_VALUE;

    public boolean knows(long id) { return known.contains(id); }

    public boolean glimpsed(long id) { return glimpsed.contains(id); }

    /** True the first time. */
    boolean learn(long id) {
        glimpsed.remove(id);
        return known.add(id);
    }

    /** True the first time, when it isn't known already. */
    boolean glimpse(long id) { return !known.contains(id) && glimpsed.add(id); }

    /** How many entries are known, so a change can be noticed without walking the Chronicle. */
    int knownCount() { return known.size(); }

    boolean full() { return known.size() + glimpsed.size() > PRUNE_AT; }

    void keep(LongSet ids) {
        known.retainAll(ids);
        glimpsed.retainAll(ids);
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag t = new CompoundTag();
        if (heardOn != Long.MIN_VALUE) t.putLong("heardOn",heardOn);
        if (studiedOn != Long.MIN_VALUE) t.putLong("studiedOn",studiedOn);
        t.putLongArray("known", known.toLongArray());
        t.putLongArray("glimpsed", glimpsed.toLongArray());
        return t;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        heardOn = tag.contains("heardOn") ? tag.getLong("heardOn") : Long.MIN_VALUE;
        studiedOn = tag.contains("studiedOn") ? tag.getLong("studiedOn") : Long.MIN_VALUE;
        known.clear();
        glimpsed.clear();
        for (long id : tag.getLongArray("known")) known.add(id);
        for (long id : tag.getLongArray("glimpsed")) glimpsed.add(id);
    }
}
