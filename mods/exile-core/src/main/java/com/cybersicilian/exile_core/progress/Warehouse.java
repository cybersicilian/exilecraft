package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile_core.multiblock.storehouse.StorehouseControllerBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.items.IItemHandler;

/** Inspect on use only. Never simulate extraction, open a second menu or poll inventories. */
final class Warehouse {
    private Warehouse() {}

    static void inspect(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)
                || player.isSpectator()) return;
        var level = player.serverLevel();
        var pos = event.getPos();
        var entity = level.getBlockEntity(pos);
        if (entity == null) return;
        if (entity instanceof StorehouseControllerBlockEntity store) {
            if (store.stocked()) WorkEvidence.credit(player, "storehouse");
            return;
        }
        String action = switch (BuiltInRegistries.BLOCK.getKey(entity.getBlockState().getBlock()).toString()) {
            case "storagedrawers:controller" -> "drawers";
            case "create:item_vault" -> "vault";
            default -> null;
        };
        if (action == null) return;
        var items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, event.getFace());
        if (items != null && stocked(items)) WorkEvidence.credit(player, action);
    }

    static boolean stocked(IItemHandler items) {
        Item first = null;
        for (int i = 0, slots = items.getSlots(); i < slots; i++) {
            var stack = items.getStackInSlot(i);
            if (stack.isEmpty()) continue;
            if (first != null && first != stack.getItem()) return true;
            first = stack.getItem();
        }
        return false;
    }
}
