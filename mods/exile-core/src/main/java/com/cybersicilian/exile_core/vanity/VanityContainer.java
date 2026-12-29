package com.cybersicilian.exile_core.vanity;

import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.cybersicilian.exile_core.vanity.dye.Dyes;
import com.mojang.datafixers.util.Pair;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The player's vanity places and row dyes as a {@link Container}, read and written straight through to their {@link
 * VanityItems} attachment, so the inventory menu's slots sync them to the owner and a change is sent to everyone
 * tracking them. A {@code shut} supplier lets a menu refuse placement for a moment (a worn backpack's, while it
 * shift-clicks in bulk, so gear doesn't land in a vanity place).
 */
public final class VanityContainer implements Container {
    private final Player player;
    private final BooleanSupplier shut;

    public VanityContainer(Player player, BooleanSupplier shut) {
        this.player = player;
        this.shut = shut;
    }

    private VanityItems items() { return player.getData(Vanity.ITEMS.get()); }

    /** Whether the owner's body takes nothing in this place ({@link Vanity#barred}): its slots are not offered. */
    public boolean barred(Place p) { return Vanity.barred(player, p); }

    @Override public int getContainerSize() { return VanityItems.SIZE; }

    @Override public boolean isEmpty() { return items().all().stream().allMatch(ItemStack::isEmpty); }

    @Override public ItemStack getItem(int slot) { return items().get(slot); }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack s = items().get(slot);
        if (s.isEmpty() || amount <= 0) return ItemStack.EMPTY;
        ItemStack taken = s.split(amount);
        setChanged();
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack s = items().get(slot);
        items().set(slot, ItemStack.EMPTY);
        return s;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        Vanity.setPlace(player, slot, stack);
        setChanged();
    }

    @Override public int getMaxStackSize() { return 1; }

    @Override
    public void setChanged() {
        if (player instanceof ServerPlayer sp) Vanity.broadcast(sp);
    }

    @Override public boolean stillValid(Player p) { return p == player; }

    @Override
    public void clearContent() {
        for (int i = 0; i < getContainerSize(); i++) items().set(i, ItemStack.EMPTY);
        setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (shut.getAsBoolean()) return false;
        return slot < VanityItems.PLACES ? Vanity.fits(Place.values()[slot], stack, player) : Dyes.fits(stack);
    }

    /** One vanity place in the inventory menu; inactive in a view with no room for it ({@link VanityLayout#has}). */
    public static final class VanitySlot extends Slot {
        private final Place place;
        private final boolean active;

        public VanitySlot(VanityContainer container, Place place, int x, int y, boolean active) {
            super(container, place.ordinal(), x, y);
            this.place = place;
            this.active = active;
        }

        public Place place() { return place; }

        @Override public boolean isActive() { return active && !((VanityContainer) container).barred(place); }

        @Override public boolean mayPlace(ItemStack stack) { return container.canPlaceItem(place.ordinal(), stack); }

        @Override public int getMaxStackSize() { return 1; }

        @Override
        public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
            ResourceLocation icon = switch (place) {
                case HEAD -> InventoryMenu.EMPTY_ARMOR_SLOT_HELMET;
                case CHEST -> InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE;
                case LEGS -> InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS;
                case FEET -> InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS;
                case CAPE -> Vanity.EMPTY_CAPE_SLOT;
                case FACE, NECK, WAIST, HANDS -> Vanity.id("item/empty_slot_" + place.name().toLowerCase(java.util.Locale.ROOT));
            };
            return Pair.of(InventoryMenu.BLOCK_ATLAS, icon);
        }
    }
}
