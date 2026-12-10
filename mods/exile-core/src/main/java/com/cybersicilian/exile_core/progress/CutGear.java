package com.cybersicilian.exile_core.progress;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.minecraft.world.inventory.Slot;

/**
 * Cut items set out in the world by other mods' structure templates never reach a player (#2647, from #114): an item
 * frame showing one is emptied, an armour stand wearing or holding one loses it, and a mob keeps its cut gear (its AI
 * may need the bow) but never drops it. Checked as each entity joins a level, so it covers templates, spawners and
 * chunk loads alike; a frame or stand a player fills afterwards is untouched, since no system hands a player a cut item
 * ({@link CutItems}). A chest a template filled with fixed contents (not a loot table) loses its cut items when a player
 * opens it: every slot of an opened menu that isn't the player's own inventory is cleared of them.
 */
public final class CutGear {
    private CutGear() {}

    public static void init(IEventBus game) {
        game.addListener(CutGear::onJoin);
        game.addListener(CutGear::onOpen);
    }

    static void onOpen(PlayerContainerEvent.Open event) {
        if (event.getEntity().level().isClientSide()) return;
        for (Slot slot : event.getContainer().slots) {
            if (slot.container != event.getEntity().getInventory() && CutItems.cut(slot.getItem())) slot.set(ItemStack.EMPTY);
        }
    }

    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        switch (event.getEntity()) {
            case ItemFrame frame -> {
                if (CutItems.cut(frame.getItem())) frame.setItem(ItemStack.EMPTY, false);
            }
            case ArmorStand stand -> {
                for (EquipmentSlot slot : EquipmentSlot.values()) {
                    if (CutItems.cut(stand.getItemBySlot(slot))) stand.setItemSlot(slot, ItemStack.EMPTY);
                }
            }
            case Mob mob -> {
                for (EquipmentSlot slot : EquipmentSlot.values()) {
                    if (CutItems.cut(mob.getItemBySlot(slot))) mob.setDropChance(slot, 0.0F);
                }
            }
            default -> { }
        }
    }
}
