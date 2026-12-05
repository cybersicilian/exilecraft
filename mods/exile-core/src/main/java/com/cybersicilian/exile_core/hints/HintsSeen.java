package com.cybersicilian.exile_core.hints;

import com.cybersicilian.exile_core.data.IdSet;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalLong;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;

/**
 * The first-steps hints a player has already been shown, and the calendar day each was written in the Ledger's Diary.
 * Kept through death, so a hint never repeats.
 */
public final class HintsSeen extends IdSet {
    private final Map<String, Long> days = new HashMap<>();

    /** Written on calendar day {@code day}. */
    public void add(String id, long day) {
        add(id);
        days.put(id, day);
    }

    /** The calendar day a hint was written; empty for one met before days were kept. */
    public OptionalLong day(String id) {
        Long d = days.get(id);
        return d == null ? OptionalLong.empty() : OptionalLong.of(d);
    }

    @Override
    public void clear() {
        super.clear();
        days.clear();
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = super.serializeNBT(provider), at = new CompoundTag();
        days.forEach(at::putLong);
        tag.put("days", at);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        super.deserializeNBT(provider, tag);
        days.clear();
        CompoundTag at = tag.getCompound("days");
        for (String id : at.getAllKeys()) days.put(id, at.getLong(id));
    }
}
