package com.cybersicilian.exile.compat.filters;

import appeng.api.stacks.AEItemKey;
import appeng.util.prioritylist.IPartitionList;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** An optional ghost slot for parts with a text editor. Clearing it restores the native expression. */
public final class BusSample {
    private static final String KEY = "ExileBusFilter";
    private ItemStack sample = ItemStack.EMPTY;
    private IPartitionList partition;

    public interface Port {
        BusSample exile$sample();
    }

    public void set(ItemStack stack) {
        sample = ItemRules.configured(stack) ? stack.copyWithCount(1) : ItemStack.EMPTY;
        partition = null;
    }

    public boolean active() { return !sample.isEmpty(); }

    public IPartitionList partition() {
        if (partition == null && active()) {
            var builder = IPartitionList.builder();
            builder.add(AEItemKey.of(sample));
            partition = builder.build();
        }
        return partition;
    }

    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        set(ItemStack.parseOptional(registries, tag.getCompound(KEY)));
    }

    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        if (active()) tag.put(KEY, sample.save(registries));
        else tag.remove(KEY);
    }
}
