package com.cybersicilian.exile_core.vanity;

import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * What a player wears for looks: one stack per {@link Place}, then each place's row dye (docs/dyes.md), and which rows
 * are hidden. Shown over the real armour (and on the back) but never worn: no armour, attributes or enchantments come
 * from here. Kept through death, like the rest of Exile Core's data. Saves from before the dyes hold the five places;
 * saves from before the face, neck, waist and hand places hold their dyes right after the first five, and both load
 * into today's layout.
 */
public final class VanityItems implements INBTSerializable<CompoundTag> {
    /**
     * The places, in slot order (the order is the save's: new places go last). {@code over} is the armour slot a place
     * is drawn over (none for the cape and the places armour has no slot for); {@code row} is its row in the strip, the
     * second column holding the places beside the armour rows.
     */
    public enum Place {
        HEAD(EquipmentSlot.HEAD, 0), CHEST(EquipmentSlot.CHEST, 1), LEGS(EquipmentSlot.LEGS, 2), FEET(EquipmentSlot.FEET, 3),
        CAPE(null, 4), FACE(null, 0), NECK(null, 1), WAIST(null, 2), HANDS(null, 3);

        /** The armour slot this place is shown over; null for the cape and the places beside the armour. */
        public final EquipmentSlot over;
        /** Its row in a strip of vanity slots, from the top. */
        public final int row;

        Place(EquipmentSlot over, int row) {
            this.over = over;
            this.row = row;
        }

        /** Whether it stands in the strip's second column, beside an armour row: it has no armour slot under it. */
        public boolean beside() { return over == null && this != CAPE; }

        /** The place shown over an armour slot, or null. */
        public static Place over(EquipmentSlot slot) {
            for (Place p : values()) if (p.over == slot) return p;
            return null;
        }

        /** Head to toe, the cloak last: how a sheet lists them. */
        public static final List<Place> TOP_DOWN = List.of(HEAD, FACE, NECK, CHEST, HANDS, WAIST, LEGS, FEET, CAPE);
    }

    /** The vanity places, and all stacks: the places, then their dyes in place order. */
    public static final int PLACES = Place.values().length, SIZE = PLACES * 2;
    /** The places a save made before the dyes and before the second column held; its dyes followed them. */
    private static final int OLD_PLACES = 5;
    private static final String COUNT = "Places", HIDDEN = "Hidden", OUTFITS_KEY = "Outfits", OUTFIT = "Outfit";
    /** Whole looks kept, worn one at a time (#2152): tabs above the strip swap them in one click. */
    public static final int OUTFITS = 3;

    private final NonNullList<ItemStack> stacks = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    /** One bit per place ({@code 1 << ordinal}): a hidden row shows nothing, not even the armour under it. */
    private int hidden;
    /** The outfit worn: its places, dyes and hidden rows are the ones above. */
    private int outfit;
    /** The outfits put away, by number (the worn one's entry stays empty): places and dyes, as {@link #stacks}. */
    private final List<NonNullList<ItemStack>> kept = new java.util.ArrayList<>();
    /** The hidden rows of each outfit put away. */
    private final int[] keptHidden = new int[OUTFITS];

    public VanityItems() {
        for (int i = 0; i < OUTFITS; i++) kept.add(NonNullList.withSize(SIZE, ItemStack.EMPTY));
    }

    /** The outfit worn, 0 to {@link #OUTFITS} - 1. */
    public int outfit() { return outfit; }

    /** On the client: which outfit its owner wears, as {@code VanityPayload} says. */
    public void outfit(int o) { if (o >= 0 && o < OUTFITS) outfit = o; }

    /** What outfit {@code o} keeps in its place or dye {@code i} (the live stack for the one worn). */
    public ItemStack kept(int o, int i) { return o == outfit ? stacks.get(i) : kept.get(o).get(i); }

    /**
     * Puts the worn outfit away whole (places, dyes, hidden rows) and wears outfit {@code to}: nothing passes through the
     * bag, so nothing is lost or made twice. False when {@code to} is the one worn or no outfit.
     */
    public boolean wearOutfit(int to) {
        if (to == outfit || to < 0 || to >= OUTFITS) return false;
        NonNullList<ItemStack> away = kept.get(outfit), out = kept.get(to);
        for (int i = 0; i < SIZE; i++) {
            away.set(i, stacks.get(i));
            stacks.set(i, out.get(i));
            out.set(i, ItemStack.EMPTY);
        }
        keptHidden[outfit] = hidden;
        hidden = keptHidden[to];
        keptHidden[to] = 0;
        outfit = to;
        return true;
    }

    public ItemStack get(Place p) { return stacks.get(p.ordinal()); }

    /** The dye worn on row {@code p}, or empty. */
    public ItemStack dye(Place p) { return stacks.get(dyeIndex(p)); }

    /** Where row {@code p}'s dye is kept. */
    public static int dyeIndex(Place p) { return PLACES + p.ordinal(); }

    public ItemStack get(int i) { return stacks.get(i); }

    public void set(int i, ItemStack stack) { stacks.set(i, stack); }

    public int size() { return stacks.size(); }

    public NonNullList<ItemStack> all() { return stacks; }

    public boolean hidden(Place p) { return (hidden & 1 << p.ordinal()) != 0; }

    /** Every hidden row at once, as sent to those who see the wearer. */
    public int hiddenRows() { return hidden; }

    public void hiddenRows(int rows) { hidden = rows & (1 << PLACES) - 1; }

    public void toggle(Place p) { hidden ^= 1 << p.ordinal(); }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = ContainerHelper.saveAllItems(new CompoundTag(), stacks, provider);
        tag.putInt(COUNT, PLACES);
        if (hidden != 0) tag.putInt(HIDDEN, hidden);
        if (outfit != 0) tag.putInt(OUTFIT, outfit);
        ListTag away = new ListTag();
        for (int o = 0; o < OUTFITS; o++) {
            CompoundTag t = o == outfit ? new CompoundTag() : ContainerHelper.saveAllItems(new CompoundTag(), kept.get(o), provider);
            if (o != outfit && keptHidden[o] != 0) t.putInt(HIDDEN, keptHidden[o]);
            away.add(t);
        }
        tag.put(OUTFITS_KEY, away);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        for (int i = 0; i < stacks.size(); i++) stacks.set(i, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, stacks, provider);
        // Saves from before outfits wear outfit one, with the other two empty.
        outfit = Math.clamp(tag.getInt(OUTFIT), 0, OUTFITS - 1);
        ListTag away = tag.getList(OUTFITS_KEY, Tag.TAG_COMPOUND);
        for (int o = 0; o < OUTFITS; o++) {
            NonNullList<ItemStack> k = kept.get(o);
            for (int i = 0; i < SIZE; i++) k.set(i, ItemStack.EMPTY);
            CompoundTag t = o < away.size() ? away.getCompound(o) : new CompoundTag();
            if (o != outfit) ContainerHelper.loadAllItems(t, k, provider);
            keptHidden[o] = o == outfit ? 0 : t.getInt(HIDDEN) & (1 << PLACES) - 1;
        }
        if (!tag.contains(COUNT)) {   // before the second column: the five dyes sat at 5..9
            for (int i = OLD_PLACES; i < 2 * OLD_PLACES; i++) {
                ItemStack dye = stacks.get(i);
                stacks.set(i, ItemStack.EMPTY);
                stacks.set(PLACES + i - OLD_PLACES, dye);
            }
            settle();
        }
        hiddenRows(tag.getInt(HIDDEN));
    }

    /** Clothes that now have a place of their own (spectacles, a scarf) move there from where they were worn, if it is free. */
    private void settle() {
        for (Place from : Place.values()) {
            if (!(get(from).getItem() instanceof ClothesItem c)) continue;
            Place to = c.piece().place();
            if (to != from && get(to).isEmpty()) {
                stacks.set(to.ordinal(), get(from));
                stacks.set(from.ordinal(), ItemStack.EMPTY);
            }
        }
    }
}
