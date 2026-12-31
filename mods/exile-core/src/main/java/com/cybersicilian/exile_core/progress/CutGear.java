package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile_core.inventory.CarriedSlots;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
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
 * opens it. Personal menus also expose equipped ammunition and worn packs through slots backed by separate
 * handlers. Opening your inventory must leave those stacks alone.
 * Retired keepsakes survive storage and display in old worlds. Trade, recipes and mob drops still treat them as cut.
 */
public final class CutGear {
    private static final TagKey<Item> KEEPSAKES = TagKey.create(Registries.ITEM,
            ResourceLocation.parse("exile_core:retired_keepsakes"));

    private CutGear() {}

    private static boolean clear(ItemStack stack) {
        return CutItems.cut(stack) && !stack.is(KEEPSAKES);
    }

    public static void init(IEventBus game) {
        game.addListener(CutGear::onJoin);
        game.addListener(CutGear::onOpen);
    }

    static void onOpen(PlayerContainerEvent.Open event) {
        if (event.getEntity().level().isClientSide()) return;
        if (event.getContainer() instanceof CarriedSlots) return;
        for (Slot slot : event.getContainer().slots) {
            if (slot.container != event.getEntity().getInventory() && clear(slot.getItem())) slot.set(ItemStack.EMPTY);
        }
    }

    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        switch (event.getEntity()) {
            case ItemFrame frame -> {
                if (clear(frame.getItem())) frame.setItem(ItemStack.EMPTY, false);
            }
            case ArmorStand stand -> {
                for (EquipmentSlot slot : EquipmentSlot.values()) {
                    if (clear(stand.getItemBySlot(slot))) stand.setItemSlot(slot, ItemStack.EMPTY);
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
