package com.cybersicilian.exile_core.multiblock.form;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/** Repeated identifiers on a single ordered pass. Slots carry no stock
 * authority. An absent or unrecognised entry hides only its own drawing. */
public final class ActivityNames {
    private final List<String> names = new ArrayList<>();
    private final List<Integer> slots = new ArrayList<>();

    public void add(String name) {
        int slot = names.indexOf(name);
        if (slot < 0) {
            slot = names.size();
            names.add(name);
        }
        slots.add(slot);
    }

    public void write(CompoundTag state, String key) {
        var ids = new ListTag();
        for (String name : names) ids.add(StringTag.valueOf(name));
        state.put(key, ids);
        state.putIntArray(key + "_index", slots.stream().mapToInt(Integer::intValue).toArray());
    }

    public static String get(CompoundTag state, String key, int index) {
        int[] sequence = state.getIntArray(key + "_index");
        if (index < 0 || index >= sequence.length) return "";
        var ids = state.getList(key, Tag.TAG_STRING);
        int slot = sequence[index];
        return slot < 0 || slot >= ids.size() ? "" : ids.getString(slot);
    }
}
