package com.cybersicilian.exile_core.inventory;

import com.cybersicilian.exile_core.accessory.ArmorSlots;
import com.cybersicilian.exile_core.character.BareBody;

import com.cybersicilian.exile_core.storage.InventoryLock;
import com.mojang.datafixers.util.Pair;
import java.util.function.BooleanSupplier;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * The slots of the body that every inventory menu shares, whoever hosts it (Exile's own {@link ExileInventoryMenu}, or
 * a worn backpack's menu): armour, the offhand, and your own main rows, which stay in place but unusable until
 * {@link InventoryLock} opens them. A {@code shut} supplier lets a host refuse placement for a moment (while it
 * shift-clicks in bulk, so the offhand doesn't swallow everything).
 */
public final class BodySlots {
    /** Head to feet, with their empty icons. */
    private static final EquipmentSlot[] ARMOUR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final ResourceLocation[] ICONS = {InventoryMenu.EMPTY_ARMOR_SLOT_HELMET,
            InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE, InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS};
    public static final int ARMOUR_SLOTS = ARMOUR.length;
    private static final BooleanSupplier OPEN = () -> false;

    private BodySlots() {}

    /** Armour piece {@code k}, 0 the head to 3 the feet. */
    public static Slot armour(Inventory inv, int k, int x, int y) {
        return new Worn(inv, 39 - k, x, y, ARMOUR[k], ICONS[k], OPEN);
    }

    public static Slot offhand(Inventory inv, int x, int y, BooleanSupplier shut) {
        return new Worn(inv, 40, x, y, EquipmentSlot.OFFHAND, InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD, shut);
    }

    /** One of your own main slots (9-35). */
    public static Slot own(Inventory inv, int i, int x, int y) {
        return new Own(inv, i, x, y);
    }

    /** Which armour slot (0 head to 3 feet) an item goes in, or -1. */
    public static int armourFor(Player player, ItemStack stack) {
        EquipmentSlot es = player.getEquipmentSlotForItem(stack);
        return es.isArmor() ? 3 - es.getIndex() : -1;
    }

    /** One of your own main slots: shown always, usable once its row is open (Tailoring's pockets). */
    /** The armour place this slot is when its wearer's body takes nothing there (BareBody), else null: screens mark it. */
    @Nullable
    public static EquipmentSlot bare(Slot slot) {
        return slot instanceof Worn w && w.equipment.isArmor() && BareBody.refuses(w.owner(), w.equipment) ? w.equipment : null;
    }

    private static final class Own extends Slot {
        Own(Inventory inv, int i, int x, int y) { super(inv, i, x, y); }

        @Override
        public boolean isActive() { return !InventoryLock.isLocked(((Inventory) container).player, getContainerSlot()); }

        @Override
        public boolean mayPlace(ItemStack stack) { return isActive() && super.mayPlace(stack); }

        @Override
        public boolean mayPickup(Player p) { return isActive() && super.mayPickup(p); }
    }

    /** Armour and the offhand: what vanilla's armour slots refuse, and a pack, which goes on the back. */
    private static final class Worn extends Slot {
        private final EquipmentSlot equipment;
        private final ResourceLocation icon;
        private final BooleanSupplier shut;

        Worn(Inventory inv, int index, int x, int y, EquipmentSlot equipment, ResourceLocation icon, BooleanSupplier shut) {
            super(inv, index, x, y);
            this.equipment = equipment;
            this.icon = icon;
            this.shut = shut;
        }

        private Player owner() { return ((Inventory) container).player; }

        @Override
        public int getMaxStackSize() { return equipment.isArmor() ? 1 : super.getMaxStackSize(); }

        @Override
        public boolean mayPlace(ItemStack stack) {
            if (shut.getAsBoolean()) return false;
            if (!equipment.isArmor()) return true;
            return stack.canEquip(equipment, owner()) && ArmorSlots.accepts(stack) && !BareBody.refuses(owner(), equipment);
        }

        @Override
        public boolean mayPickup(Player p) {
            ItemStack worn = getItem();
            if (equipment.isArmor() && !worn.isEmpty() && !p.isCreative()
                    && EnchantmentHelper.has(worn, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) return false;
            return super.mayPickup(p);
        }

        @Override
        public void setByPlayer(ItemStack now, ItemStack was) {
            owner().onEquipItem(equipment, was, now);
            super.setByPlayer(now, was);
        }

        @Override
        public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() { return Pair.of(InventoryMenu.BLOCK_ATLAS, icon); }
    }
}
