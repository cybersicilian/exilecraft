package com.cybersicilian.exile_core.data;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * A saved set of ids, in insertion order: the shape of every "has this player had X yet" attachment (hints seen,
 * starter kits received). Saved as {@code {"seen": ["id", ...]}}.
 */
public class IdSet implements INBTSerializable<CompoundTag> {
    private final Set<String> seen = new LinkedHashSet<>();

    public Set<String> ids() { return Collections.unmodifiableSet(seen); }

    public boolean has(String id) { return seen.contains(id); }

    public void add(String id) { seen.add(id); }

    public void clear() { seen.clear(); }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (String id : seen) list.add(StringTag.valueOf(id));
        tag.put("seen", list);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        seen.clear();
        for (Tag t : tag.getList("seen", Tag.TAG_STRING)) seen.add(t.getAsString());
    }
}
