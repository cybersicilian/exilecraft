package com.cybersicilian.exile_core.vanity;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * What a player wears for looks: one stack per {@link Place}, then each place's row dye (docs/dyes.md). Shown over the
 * real armour (and on the back) but never worn: no armour, attributes or enchantments come from here. Kept through
 * death, like the rest of Exile Core's data. Saves from before the dyes hold the five places and load as they were.
 */
public final class VanityItems implements INBTSerializable<CompoundTag> {
    /** The five places, in slot order. */
    public enum Place {
        HEAD(EquipmentSlot.HEAD), CHEST(EquipmentSlot.CHEST), LEGS(EquipmentSlot.LEGS), FEET(EquipmentSlot.FEET), CAPE(null);

        /** The armour slot this place is shown over; null for the cape, which has none. */
        public final EquipmentSlot over;

        Place(EquipmentSlot over) { this.over = over; }

        /** The place shown over an armour slot, or null. */
        public static Place over(EquipmentSlot slot) {
            for (Place p : values()) if (p.over == slot) return p;
            return null;
        }
    }

    /** The vanity places, and all stacks: the places, then their dyes in place order. */
    public static final int PLACES = Place.values().length, SIZE = PLACES * 2;

    private final NonNullList<ItemStack> stacks = NonNullList.withSize(SIZE, ItemStack.EMPTY);

    public ItemStack get(Place p) { return stacks.get(p.ordinal()); }

    /** The dye worn on row {@code p}, or empty. */
    public ItemStack dye(Place p) { return stacks.get(dyeIndex(p)); }

    /** Where row {@code p}'s dye is kept. */
    public static int dyeIndex(Place p) { return PLACES + p.ordinal(); }

    public ItemStack get(int i) { return stacks.get(i); }

    public void set(int i, ItemStack stack) { stacks.set(i, stack); }

    public int size() { return stacks.size(); }

    public NonNullList<ItemStack> all() { return stacks; }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        return ContainerHelper.saveAllItems(new CompoundTag(), stacks, provider);
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        for (int i = 0; i < stacks.size(); i++) stacks.set(i, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, stacks, provider);
    }
}
